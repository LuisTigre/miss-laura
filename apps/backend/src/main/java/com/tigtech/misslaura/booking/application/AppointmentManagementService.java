package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.domain.ContactDetails;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What the owner can do with appointments: see them, book for a client, move, cancel and mark them. */
@Service
public class AppointmentManagementService {

    private final AppointmentRepository appointments;
    private final ClientRepository clientRepository;
    private final ClientService clients;
    private final CatalogService catalog;
    private final AvailabilityService availability;
    private final StaffService staff;
    private final AppointmentEvents events;
    private final PaymentService payments;
    private final Clock clock;

    public AppointmentManagementService(AppointmentRepository appointments, ClientRepository clientRepository,
                                        ClientService clients, CatalogService catalog, AvailabilityService availability,
                                        StaffService staff,
                                        AppointmentEvents events, PaymentService payments, Clock clock) {
        this.appointments = appointments;
        this.clientRepository = clientRepository;
        this.clients = clients;
        this.catalog = catalog;
        this.availability = availability;
        this.staff = staff;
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

    /** The owner may book at short notice: the minimum notice is ignored, everything else still applies. */
    @Transactional
    public AppointmentView create(OwnerBookingCommand command) {
        if (command.startAt() == null) {
            throw ApplicationException.badRequest("Please choose a time.");
        }
        ServiceView service = catalog.findById(command.serviceId())
                .orElseThrow(() -> ApplicationException.notFound("Service not found."));
        ClientEntity client = resolveClient(command);
        Instant start = command.startAt();
        UUID staffId = staff.resolve(command.staffId());
        if (!availability.isSlotFree(staffId, service.durationMinutes(), start, true, null)) {
            throw ApplicationException.conflict("That time is not free.");
        }
        if (command.priceCents() != null && command.priceCents() < 0) {
            throw ApplicationException.badRequest("Price cannot be negative.");
        }

        AppointmentEntity appointment = new AppointmentEntity();
        appointment.setServiceId(service.id());
        appointment.setStaffId(staffId);
        appointment.setClient(client);
        appointment.place(start, start.plus(Duration.ofMinutes(service.durationMinutes())), availability.buffer());
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointment.setPriceCents(command.priceCents() == null ? service.priceCents() : command.priceCents());
        appointment.setServiceName(service.name());
        appointment.setClientNotes(BookingService.blankToNull(command.notes()));
        appointment.setOwnerNotes(BookingService.blankToNull(command.ownerNotes()));
        appointment.setSource(AppointmentSource.OWNER);
        appointment.setCancelToken(BookingService.newCancelToken());
        AppointmentEntity saved = saveChecked(appointment);
        events.confirmed(saved);
        return saved.toView();
    }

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
        if (!availability.isSlotFree(appointment.getStaffId(), (int) length.toMinutes(), newStart, true, id)) {
            throw ApplicationException.conflict("That time is not free.");
        }
        Instant previousStart = appointment.getStartAt();
        appointment.place(newStart, newStart.plus(length), availability.buffer());
        AppointmentEntity saved = saveChecked(appointment);
        events.rescheduled(saved, previousStart);
        return saved.toView();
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
        if (target == AppointmentStatus.CONFIRMED && !appointments
                .findOverlappingExcluding(appointment.getStaffId(), appointment.getStartAt(), appointment.getEndAt(), AppointmentStatus.HOLDING_SLOT, id)
                .isEmpty()) {
            throw ApplicationException.conflict("Another appointment is booked at that time.");
        }
        if (current == AppointmentStatus.AWAITING_PAYMENT) {
            payments.closeOpenCheckouts(id);
            appointment.setPaymentExpiresAt(null);
        }
        appointment.setStatus(target);
        appointment.setCancelledAt(target == AppointmentStatus.CANCELLED ? clock.instant() : null);
        AppointmentEntity saved = saveChecked(appointment);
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
