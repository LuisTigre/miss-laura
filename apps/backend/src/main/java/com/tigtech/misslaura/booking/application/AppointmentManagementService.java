package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.scheduling.domain.Placement;
import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.domain.ClientIdentity;
import com.tigtech.misslaura.booking.domain.ContactDetails;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.RulesResolver;
import com.tigtech.misslaura.catalog.domain.CalendarDirectory;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What the owner can do with appointments: see them, book for a client, move, cancel and mark them. */
@Service
public class AppointmentManagementService {

    private final AppointmentRepository appointments;
    private final ClientRepository clientRepository;
    private final ClientService clients;
    private final CatalogService catalog;
    private final ClientGroupService groups;
    private final RulesResolver rules;
    private final CalendarDirectory calendars;
    private final BusinessSettingsService settings;
    private final AvailabilityService availability;
    private final AppointmentEvents events;
    private final PaymentService payments;
    private final ClientPriceService clientPrices;
    private final LoyaltyService loyalty;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    private StaffAssignment staffAssignment;
    @org.springframework.beans.factory.annotation.Autowired
    private StaffService staff;

    public AppointmentManagementService(AppointmentRepository appointments, ClientRepository clientRepository,
                                        ClientService clients, CatalogService catalog, ClientGroupService groups, RulesResolver rules,
                                        CalendarDirectory calendars, BusinessSettingsService settings, AvailabilityService availability,
                                        AppointmentEvents events, PaymentService payments, ClientPriceService clientPrices, LoyaltyService loyalty,
                                        Clock clock) {
        this.clientPrices = clientPrices;
        this.loyalty = loyalty;
        this.appointments = appointments;
        this.clientRepository = clientRepository;
        this.clients = clients;
        this.catalog = catalog;
        this.groups = groups;
        this.rules = rules;
        this.calendars = calendars;
        this.settings = settings;
        this.availability = availability;
        this.events = events;
        this.payments = payments;
        this.clock = clock;
    }

    /** Appointments that overlap [from, to), oldest first, optionally narrowed to one status. */
    @Transactional(readOnly = true)
    public List<AppointmentView> list(Instant from, Instant to, AppointmentStatus status) {
        return appointments.findInRange(from, to).stream()
                .filter(a -> status == null || a.getStatus() == status)
                .map(AppointmentEntity::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public AppointmentView get(UUID id) {
        return load(id).toView();
    }

    /**
     * The appointment as a message should describe it now: current time, price, deposit and loyalty reward.
     * Empty when the appointment is gone.
     */
    @Transactional(readOnly = true)
    public Optional<AppointmentSnapshot> snapshotForMessage(UUID id) {
        return appointments.findWithClient(id).map(events::snapshot);
    }

    /**
     * The owner may book any time that is free on the calendar: she is not limited to the group's slots or windows,
     * and the minimum notice is ignored. Only a time that is already taken is refused.
     */
    @Transactional
    public AppointmentView create(OwnerBookingCommand command) {
        if (command.startAt() == null) {
            throw ApplicationException.badRequest("Please choose a time.");
        }
        ServiceView service = command.serviceId() == null ? null : catalog.findById(command.serviceId())
                .orElseThrow(() -> ApplicationException.notFound("Service not found."));
        ClientEntity client = resolveClient(command);
        ClientGroupView group = resolveGroup(command, client);
        EffectiveBookingRules effective = rules.forLink(group, null, client.ruleSet());
        int minutes = service != null ? service.durationMinutes()
                : command.durationMinutes() != null ? command.durationMinutes() : effective.timeOnlyDurationMinutes();
        if (minutes < 1 || minutes > 24 * 60) {
            throw ApplicationException.badRequest("The appointment length must be between 1 minute and 24 hours.");
        }
        if (command.priceCents() != null && command.priceCents() < 0) {
            throw ApplicationException.badRequest("Price cannot be negative.");
        }
        UUID calendarId = command.calendarId() == null ? group.calendarId() : command.calendarId();
        if (!calendars.exists(calendarId)) {
            throw ApplicationException.notFound("Calendar not found.");
        }
        Instant start = command.startAt();
        Instant end = start.plus(Duration.ofMinutes(minutes));
        Duration buffer = Duration.ofMinutes(effective.bufferMinutes());
        Placement placement = availability.placeAt(calendarId, start, end, effective.bufferMinutes(), null,
                        service == null ? null : service.id(), command.staffId())
                .orElseThrow(() -> ApplicationException.conflict(command.staffId() == null ? "That time is not free." : "That person is not free at that time."));

        if (command.agreedPriceCents() != null && (command.agreedPriceCents() < 0 || command.agreedPriceCents() > BookingService.MAX_AGREED_PRICE_CENTS)) {
            throw ApplicationException.badRequest("The agreed price is not valid.");
        }
        int price = service == null ? 0 : groups.offered(group.id()).stream()
                .filter(o -> o.service().id().equals(service.id())).findFirst()
                .map(o -> clientPrices.apply(o, Optional.of(client), ClientIdentity.OWNER_BOOKING).priceCents()).orElse(service.priceCents());
        AppointmentEntity appointment = new AppointmentEntity();
        appointment.setServiceId(service == null ? null : service.id());
        appointment.setServiceName(service == null ? group.name() : service.name());
        appointment.setCalendarId(calendarId);
        appointment.setGroupId(group.id());
        appointment.setClient(client);
        staffAssignment.assign(appointment, placement.staffId());
        appointment.place(start, end, buffer);
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointment.setPriceCents(command.priceCents() == null ? price : command.priceCents());
        appointment.setAgreedPriceCents(command.agreedPriceCents());
        appointment.setPaymentMode(command.paymentMode());
        appointment.setClientNotes(BookingService.blankToNull(command.notes()));
        appointment.setOwnerNotes(BookingService.blankToNull(command.ownerNotes()));
        appointment.setSource(AppointmentSource.OWNER);
        appointment.setLoyaltyVisible(true);
        appointment.setCancelToken(BookingService.newCancelToken());
        AppointmentEntity saved = saveChecked(appointment);
        events.confirmed(saved);
        return saved.toView();
    }

    /** Moves an appointment to any time that is free on its calendar. */
    @Transactional
    public AppointmentView reschedule(UUID id, Instant newStart) {
        AppointmentEntity appointment = load(id);
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw ApplicationException.conflict("Only confirmed appointments can be moved.");
        }
        if (newStart == null) {
            throw ApplicationException.badRequest("Please choose a time.");
        }
        Duration length = Duration.between(appointment.getStartAt(), appointment.getEndAt());
        int bufferMinutes = bufferOf(appointment);
        Placement placement = availability.placeAt(appointment.getCalendarId(), newStart, newStart.plus(length), bufferMinutes, id,
                        appointment.getServiceId(), activeStaffOf(appointment))
                .orElseThrow(() -> ApplicationException.conflict("That time is not free."));
        Instant previousStart = appointment.getStartAt();
        if (!java.util.Objects.equals(placement.staffId(), appointment.getStaffId())) {
            staffAssignment.assign(appointment, placement.staffId());
        }
        appointment.place(newStart, newStart.plus(length), Duration.ofMinutes(bufferMinutes));
        AppointmentEntity saved = saveChecked(appointment);
        events.rescheduled(saved, previousStart);
        return saved.toView();
    }

    /** Gives an upcoming appointment to another staff member (or, with null, to whoever is free). */
    @Transactional
    public AppointmentView assignStaff(UUID id, UUID staffId) {
        AppointmentEntity appointment = load(id);
        if (!AppointmentStatus.HOLDING_SLOT.contains(appointment.getStatus())) {
            throw ApplicationException.conflict("Only upcoming appointments can be given to someone else.");
        }
        Placement placement = availability.placeAt(appointment.getCalendarId(), appointment.getStartAt(), appointment.getEndAt(),
                        bufferOf(appointment), id, appointment.getServiceId(), staffId)
                .orElseThrow(() -> ApplicationException.conflict("That person is not free at that time."));
        staffAssignment.assign(appointment, placement.staffId());
        AppointmentEntity saved = saveChecked(appointment);
        events.updated(saved);
        return saved.toView();
    }

    /** The appointment's staff member while they are still active, so a move keeps them; else null, for whoever is free. */
    private UUID activeStaffOf(AppointmentEntity appointment) {
        UUID staffId = appointment.getStaffId();
        return staffId != null && staff.find(staffId).map(com.tigtech.misslaura.scheduling.domain.StaffView::active).orElse(false) ? staffId : null;
    }

    @Transactional
    public AppointmentView cancel(UUID id) {
        return changeStatus(id, AppointmentStatus.CANCELLED);
    }

    /**
     * Allowed moves: waiting for deposit to confirmed or cancelled; confirmed to completed, no-show or cancelled; completed and no-show can swap or go back to
     * confirmed (when the time is still free of other confirmed appointments). A cancelled booking stays cancelled:
     * book a new one instead.
     */
    @Transactional
    public AppointmentView changeStatus(UUID id, AppointmentStatus target) {
        if (target == null) {
            throw ApplicationException.badRequest("Please choose a status.");
        }
        AppointmentEntity appointment = load(id);
        AppointmentStatus current = appointment.getStatus();
        if (current == target) {
            return appointment.toView();
        }
        boolean allowed = switch (current) {
            case AWAITING_PAYMENT -> target == AppointmentStatus.CONFIRMED || target == AppointmentStatus.CANCELLED;
            case CONFIRMED -> target != AppointmentStatus.AWAITING_PAYMENT;
            case COMPLETED, NO_SHOW -> target == AppointmentStatus.CONFIRMED || target == AppointmentStatus.COMPLETED
                    || target == AppointmentStatus.NO_SHOW;
            case CANCELLED -> false;
        };
        if (!allowed) {
            throw ApplicationException.conflict(current == AppointmentStatus.CANCELLED
                    ? "A cancelled appointment cannot be changed. Book a new one instead."
                    : "This status change is not allowed.");
        }
        // Like the database guard: only an appointment of the same staff member (or both without one) is in the way.
        if (target == AppointmentStatus.CONFIRMED && appointments
                .findOverlappingOnCalendarExcluding(appointment.getCalendarId(), appointment.getStartAt(), appointment.getEndAt(),
                        AppointmentStatus.HOLDING_SLOT, id)
                .stream().anyMatch(other -> java.util.Objects.equals(other.getStaffId(), appointment.getStaffId()))) {
            throw ApplicationException.conflict("Another appointment is booked at that time.");
        }
        if (current == AppointmentStatus.AWAITING_PAYMENT) {
            payments.closeOpenCheckouts(id);
            appointment.setPaymentExpiresAt(null);
        }
        appointment.setStatus(target);
        appointment.setCancelledAt(target == AppointmentStatus.CANCELLED ? clock.instant() : null);
        AppointmentEntity saved = saveChecked(appointment);
        if (target == AppointmentStatus.COMPLETED) {
            loyalty.onCompleted(saved);
        } else {
            loyalty.onStatusChanged(saved, current, target);
        }
        if (target == AppointmentStatus.CANCELLED) {
            if (current != AppointmentStatus.AWAITING_PAYMENT) {
                events.cancelled(saved, false);
            }
        } else if (current == AppointmentStatus.AWAITING_PAYMENT) {
            events.confirmed(saved);
        } else if (target == AppointmentStatus.COMPLETED) {
            events.completed(saved);
        }
        return saved.toView();
    }

    /** Records the agreed price (or clears it with null); the total then follows it. */
    @Transactional
    public AppointmentView setAgreedPrice(UUID id, Integer agreedPriceCents) {
        if (agreedPriceCents != null && (agreedPriceCents < 0 || agreedPriceCents > BookingService.MAX_AGREED_PRICE_CENTS)) {
            throw ApplicationException.badRequest("The agreed price is not valid.");
        }
        AppointmentEntity appointment = load(id);
        appointment.setAgreedPriceCents(agreedPriceCents);
        return appointments.save(appointment).toView();
    }

    /** For a booking paid by cash or transfer: the owner records that the money arrived. */
    @Transactional
    public AppointmentView markManualPaid(UUID id) {
        return payments.markManualPaidByOwner(id).toView();
    }

    @Transactional
    public AppointmentView markDepositPaid(UUID id) {
        return payments.markPaidByOwner(id).toView();
    }

    @Transactional
    public AppointmentView editOwnerNotes(UUID id, String ownerNotes) {
        AppointmentEntity appointment = load(id);
        appointment.setOwnerNotes(BookingService.blankToNull(ownerNotes));
        return appointments.save(appointment).toView();
    }

    private int bufferOf(AppointmentEntity appointment) {
        ClientGroupView group = appointment.getGroupId() == null ? null : groups.find(appointment.getGroupId()).orElse(null);
        return group == null ? settings.get().bufferMinutes() : rules.forLink(group, null, null).bufferMinutes();
    }

    private ClientGroupView resolveGroup(OwnerBookingCommand command, ClientEntity client) {
        if (command.groupId() != null) {
            return groups.get(command.groupId());
        }
        if (client.getGroupId() != null) {
            Optional<ClientGroupView> own = groups.find(client.getGroupId()).filter(ClientGroupView::active);
            if (own.isPresent()) {
                return own.get();
            }
        }
        if (command.serviceId() != null) {
            Optional<ClientGroupView> offering = groups.defaultGroupFor(command.serviceId());
            if (offering.isPresent()) {
                return offering.get();
            }
        }
        return groups.list().stream().filter(ClientGroupView::active).findFirst()
                .orElseThrow(() -> ApplicationException.conflict("Create a client group first."));
    }

    private ClientEntity resolveClient(OwnerBookingCommand command) {
        if (command.clientId() != null) {
            return clientRepository.findById(command.clientId())
                    .orElseThrow(() -> ApplicationException.notFound("Client not found."));
        }
        String fullName = command.fullName() == null ? "" : command.fullName().trim();
        if (fullName.isEmpty()) {
            throw ApplicationException.badRequest("Please choose a client or enter a name.");
        }
        String phone = ContactDetails.normalizePhone(command.phone());
        String email = ContactDetails.normalizeEmail(command.email());
        if (phone != null && !ContactDetails.isValidPhone(phone)) {
            throw ApplicationException.badRequest("Please enter a valid phone number.");
        }
        if (email != null && !ContactDetails.isValidEmail(email)) {
            throw ApplicationException.badRequest("Please enter a valid email address.");
        }
        return clients.findOrCreate(fullName, phone, email, null);
    }

    private AppointmentEntity saveChecked(AppointmentEntity appointment) {
        try {
            return appointments.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            throw ApplicationException.conflict("That time is not free.");
        }
    }

    private AppointmentEntity load(UUID id) {
        return appointments.findWithClient(id).orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
    }
}
