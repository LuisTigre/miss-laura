package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.domain.CancellationPolicy;
import com.tigtech.misslaura.booking.domain.ContactDetails;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/** The client-facing booking flow: no account, a secret cancel token is the only handle on a booking. */
@Service
public class BookingService {

    static final String SLOT_TAKEN = "Sorry, that time was just taken. Please pick another time.";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final CatalogService catalog;
    private final AvailabilityService availability;
    private final BusinessSettingsService settings;
    private final StaffService staff;
    private final ClientService clients;
    private final AppointmentRepository appointments;
    private final AppointmentEvents events;
    private final PaymentService payments;
    private final Clock clock;

    public BookingService(CatalogService catalog, AvailabilityService availability, BusinessSettingsService settings,
                          StaffService staff, ClientService clients, AppointmentRepository appointments, AppointmentEvents events, PaymentService payments,
                          Clock clock) {
        this.catalog = catalog;
        this.availability = availability;
        this.settings = settings;
        this.staff = staff;
        this.clients = clients;
        this.appointments = appointments;
        this.events = events;
        this.payments = payments;
        this.clock = clock;
    }

    /**
     * Books a public appointment. The slot is checked again inside this transaction, and the database refuses
     * an overlapping confirmed appointment even if two requests race past the check.
     *
     * A filled honeypot field means a bot: it gets a convincing confirmation and nothing is saved.
     */
    @Transactional
    public AppointmentSummary bookPublic(PublicBookingCommand command) {
        if (command.website() != null && !command.website().isBlank()) {
            return decoy(command);
        }
        String fullName = command.fullName() == null ? "" : command.fullName().trim();
        String phone = ContactDetails.normalizePhone(command.phone());
        String email = ContactDetails.normalizeEmail(command.email());
        validateContact(fullName, phone, email, command.notes());
        if (command.startAt() == null) {
            throw ApplicationException.badRequest("Please choose a time.");
        }

        ServiceView service = catalog.findActiveBySlug(command.serviceSlug() == null ? "" : command.serviceSlug())
                .orElseThrow(() -> ApplicationException.notFound("This service is not available."));
        UUID staffId = staff.defaultStaffId();
        if (!availability.isSlotFree(staffId, service.durationMinutes(), command.startAt(), false, null)) {
            throw ApplicationException.conflict(SLOT_TAKEN);
        }

        ClientEntity client = clients.findOrCreate(fullName, phone, email, null);
        AppointmentEntity appointment = new AppointmentEntity();
        appointment.setServiceId(service.id());
        appointment.setStaffId(staffId);
        appointment.setClient(client);
        appointment.place(command.startAt(), command.startAt().plus(Duration.ofMinutes(service.durationMinutes())), availability.buffer());
        boolean needsOnlineDeposit = service.depositCents() > 0 && payments.onlineEnabled();
        appointment.setStatus(needsOnlineDeposit ? AppointmentStatus.AWAITING_PAYMENT : AppointmentStatus.CONFIRMED);
        appointment.setDepositCents(service.depositCents());
        if (needsOnlineDeposit) {
            appointment.setPaymentExpiresAt(clock.instant().plus(payments.hold()));
        }
        appointment.setPriceCents(service.priceCents());
        appointment.setServiceName(service.name());
        appointment.setClientNotes(blankToNull(command.notes()));
        appointment.setSource(AppointmentSource.PUBLIC);
        appointment.setCancelToken(newCancelToken());
        try {
            appointments.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            throw ApplicationException.conflict(SLOT_TAKEN);
        }
        if (needsOnlineDeposit) {
            payments.startCheckout(appointment, service.currency());
        } else {
            events.confirmed(appointment);
        }
        return summarize(appointment);
    }

    @Transactional
    public AppointmentSummary findByToken(String token) {
        AppointmentEntity appointment = byToken(token);
        payments.catchUp(appointment);
        return summarize(appointment);
    }

    @Transactional
    public AppointmentSummary cancelByToken(String token) {
        AppointmentEntity appointment = byToken(token);
        Optional<String> blocked = blockedReason(appointment);
        if (blocked.isPresent()) {
            throw ApplicationException.conflict(blocked.get());
        }
        if (appointment.getStatus() == AppointmentStatus.AWAITING_PAYMENT) {
            payments.release(appointment);
            return summarize(appointment);
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancelledAt(clock.instant());
        appointments.save(appointment);
        events.cancelled(appointment, true);
        return summarize(appointment);
    }

    private AppointmentSummary decoy(PublicBookingCommand command) {
        Instant start = command.startAt() == null ? clock.instant() : command.startAt();
        ServiceView service = catalog.findActiveBySlug(command.serviceSlug() == null ? "" : command.serviceSlug()).orElse(null);
        int minutes = service == null ? 60 : service.durationMinutes();
        AppointmentView view = new AppointmentView(null, null, service == null ? "Appointment" : service.name(), null,
                command.fullName(), command.phone(), command.email(), start, start.plus(Duration.ofMinutes(minutes)),
                AppointmentStatus.CONFIRMED, service == null ? 0 : service.priceCents(), command.notes(), null,
                newCancelToken(), AppointmentSource.PUBLIC, null, clock.instant(), 0, 0, null, null);
        return new AppointmentSummary(view, service == null ? "PLN" : service.currency(), true, null, null);
    }

    AppointmentSummary summarize(AppointmentEntity appointment) {
        AppointmentView view = appointment.toView();
        String currency = catalog.findById(view.serviceId()).map(ServiceView::currency).orElse("PLN");
        Optional<String> blocked = blockedReason(appointment);
        return new AppointmentSummary(view, currency, blocked.isEmpty(), blocked.orElse(null),
                payments.openCheckoutUrl(appointment).orElse(null));
    }

    private Optional<String> blockedReason(AppointmentEntity appointment) {
        return CancellationPolicy.blockedReason(appointment.getStatus(), appointment.getStartAt(), clock.instant(),
                settings.get().cancellationNoticeHours());
    }

    private AppointmentEntity byToken(String token) {
        return appointments.findByCancelToken(token == null ? "" : token)
                .orElseThrow(() -> ApplicationException.notFound("We could not find this booking."));
    }

    static void validateContact(String fullName, String phone, String email, String notes) {
        if (fullName.isEmpty()) {
            throw ApplicationException.badRequest("Please enter your name.");
        }
        if (fullName.length() > 160) {
            throw ApplicationException.badRequest("That name is too long.");
        }
        if (phone == null && email == null) {
            throw ApplicationException.badRequest("Please leave a phone number or an email address.");
        }
        if (phone != null && !ContactDetails.isValidPhone(phone)) {
            throw ApplicationException.badRequest("Please enter a valid phone number.");
        }
        if (email != null && !ContactDetails.isValidEmail(email)) {
            throw ApplicationException.badRequest("Please enter a valid email address.");
        }
        if (notes != null && notes.length() > 1000) {
            throw ApplicationException.badRequest("Notes are too long (1000 characters at most).");
        }
    }

    static String newCancelToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
