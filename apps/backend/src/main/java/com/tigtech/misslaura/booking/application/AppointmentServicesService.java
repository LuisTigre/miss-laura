package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.domain.ClientIdentity;
import com.tigtech.misslaura.booking.domain.ServiceAttachmentRules;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.AppointmentServiceEntity;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.RulesResolver;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Services done: what the owner and the client agreed and did, recorded on an appointment at any time, even after it is
 * completed. The booking-time service stays as it was. Attaching never moves anything on the calendar by itself: for an
 * appointment that has not happened yet the change returns an offer to resize it, and only {@link #applyLength} does.
 */
@Service
public class AppointmentServicesService {

    static final int MAX_PRICE_CENTS = BookingService.MAX_AGREED_PRICE_CENTS;

    private final AppointmentRepository appointments;
    private final CatalogService catalog;
    private final ClientGroupService groups;
    private final ClientPriceService clientPrices;
    private final RulesResolver rules;
    private final BusinessSettingsService settings;
    private final AvailabilityService availability;
    private final AppointmentEvents events;
    private final Clock clock;

    public AppointmentServicesService(AppointmentRepository appointments, CatalogService catalog, ClientGroupService groups,
                                      ClientPriceService clientPrices, RulesResolver rules, BusinessSettingsService settings,
                                      AvailabilityService availability, AppointmentEvents events, Clock clock) {
        this.appointments = appointments;
        this.catalog = catalog;
        this.groups = groups;
        this.clientPrices = clientPrices;
        this.rules = rules;
        this.settings = settings;
        this.availability = availability;
        this.events = events;
        this.clock = clock;
    }

    /** The new length of a future appointment and whether it fits; {@code overlaps} lists the appointments it would run into. */
    public record LengthOffer(int durationMinutes, Instant endAt, boolean fits, List<AppointmentView> overlaps) {
    }

    /** The appointment after a change, with an offer to resize it when it has not happened yet and its length would change. */
    public record Change(AppointmentView appointment, LengthOffer lengthOffer) {
    }

    /** Attaches a service; the price is copied from what this client would pay for it (hers, the group's, the catalog's) unless given. */
    @Transactional
    public Change attach(UUID appointmentId, UUID serviceId, Integer priceCents) {
        AppointmentEntity appointment = load(appointmentId);
        requireOpen(appointment);
        if (serviceId == null) {
            throw ApplicationException.badRequest("Please choose a service.");
        }
        ServiceView service = catalog.findById(serviceId).orElseThrow(() -> ApplicationException.notFound("Service not found."));
        if (appointment.getServicesDone().stream().anyMatch(row -> row.getServiceId().equals(serviceId))) {
            throw ApplicationException.conflict("That service is already on this appointment.");
        }
        int price = priceCents != null ? checkedPrice(priceCents) : effectivePrice(appointment, service);
        AppointmentServiceEntity row = new AppointmentServiceEntity();
        row.setAppointment(appointment);
        row.setServiceId(service.id());
        row.setServiceName(service.name());
        row.setPriceCents(price);
        row.setDurationMinutes(service.durationMinutes());
        row.setCreatedAt(clock.instant());
        appointment.getServicesDone().add(row);
        return changed(appointments.saveAndFlush(appointment));
    }

    @Transactional
    public Change updatePrice(UUID appointmentId, UUID rowId, int priceCents) {
        AppointmentEntity appointment = load(appointmentId);
        requireOpen(appointment);
        row(appointment, rowId).setPriceCents(checkedPrice(priceCents));
        return changed(appointments.saveAndFlush(appointment));
    }

    @Transactional
    public Change remove(UUID appointmentId, UUID rowId) {
        AppointmentEntity appointment = load(appointmentId);
        requireOpen(appointment);
        appointment.getServicesDone().remove(row(appointment, rowId));
        return changed(appointments.saveAndFlush(appointment));
    }

    /**
     * Resizes a future appointment to the sum of its services' durations, after the owner confirmed. Refused when the new
     * length would run into another appointment or time off, or when the appointment is past, completed or not holding a time.
     */
    @Transactional
    public AppointmentView applyLength(UUID appointmentId) {
        AppointmentEntity appointment = load(appointmentId);
        var proposal = ServiceAttachmentRules.proposeLength(appointment.getStatus(), appointment.getStartAt(), appointment.getEndAt(),
                clock.instant(), appointment.doneServices())
                .orElseThrow(() -> ApplicationException.conflict("This appointment's length cannot change."));
        int buffer = bufferOf(appointment);
        if (!fitsLonger(appointment, proposal.endAt(), buffer)) {
            throw ApplicationException.conflict("The longer appointment would overlap another booking or time off. Move that first.");
        }
        appointment.place(appointment.getStartAt(), proposal.endAt(), Duration.ofMinutes(buffer));
        AppointmentEntity saved = appointments.saveAndFlush(appointment);
        events.updated(saved);
        return saved.toView();
    }

    /** The same person keeps the longer appointment; without staff members, the calendar just has to be free. */
    private boolean fitsLonger(AppointmentEntity appointment, Instant newEnd, int buffer) {
        return availability.placeAt(appointment.getCalendarId(), appointment.getStartAt(), newEnd, buffer, appointment.getId(),
                appointment.getServiceId(), appointment.getStaffId()).isPresent();
    }

    private Change changed(AppointmentEntity appointment) {
        AppointmentView view = appointment.toView();
        Optional<LengthOffer> offer = ServiceAttachmentRules.proposeLength(appointment.getStatus(), appointment.getStartAt(),
                appointment.getEndAt(), clock.instant(), view.servicesDone()).map(p -> offerOf(appointment, p));
        return new Change(view, offer.orElse(null));
    }

    private LengthOffer offerOf(AppointmentEntity appointment, ServiceAttachmentRules.LengthProposal proposal) {
        int buffer = bufferOf(appointment);
        Instant guardEnd = proposal.endAt().plus(Duration.ofMinutes(buffer));
        List<AppointmentView> overlaps = appointments.findOverlappingOnCalendarExcluding(appointment.getCalendarId(),
                appointment.getStartAt(), guardEnd, AppointmentStatus.HOLDING_SLOT, appointment.getId()).stream()
                .map(AppointmentEntity::toView).toList();
        boolean fits = fitsLonger(appointment, proposal.endAt(), buffer);
        return new LengthOffer(proposal.durationMinutes(), proposal.endAt(), fits, overlaps);
    }

    /** What this client pays for the service: the owner is booking, so her own price beats the group's, which beats the catalog's. */
    private int effectivePrice(AppointmentEntity appointment, ServiceView service) {
        ClientGroupView group = appointment.getGroupId() == null ? null : groups.find(appointment.getGroupId()).orElse(null);
        OfferedService offered = group == null ? null : groups.offered(group.id()).stream()
                .filter(o -> o.service().id().equals(service.id())).findFirst().orElse(null);
        if (offered == null) {
            offered = new OfferedService(service, service.priceCents(), service.depositCents());
        }
        return clientPrices.apply(offered, Optional.of(appointment.getClient()), ClientIdentity.OWNER_BOOKING).priceCents();
    }

    private int bufferOf(AppointmentEntity appointment) {
        ClientGroupView group = appointment.getGroupId() == null ? null : groups.find(appointment.getGroupId()).orElse(null);
        return group == null ? settings.get().bufferMinutes() : rules.forLink(group, null, null).bufferMinutes();
    }

    private static int checkedPrice(int priceCents) {
        if (priceCents < 0 || priceCents > MAX_PRICE_CENTS) {
            throw ApplicationException.badRequest("The price is not valid.");
        }
        return priceCents;
    }

    private static void requireOpen(AppointmentEntity appointment) {
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw ApplicationException.conflict("A cancelled appointment has no services done.");
        }
    }

    private static AppointmentServiceEntity row(AppointmentEntity appointment, UUID rowId) {
        return appointment.getServicesDone().stream().filter(r -> r.getId().equals(rowId)).findFirst()
                .orElseThrow(() -> ApplicationException.notFound("That service is not on this appointment."));
    }

    private AppointmentEntity load(UUID id) {
        return appointments.findWithClient(id).orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
    }
}
