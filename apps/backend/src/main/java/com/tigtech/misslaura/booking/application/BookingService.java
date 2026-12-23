package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.shared.domain.Languages;
import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.domain.CancellationPolicy;
import com.tigtech.misslaura.booking.domain.ClientIdentity;
import com.tigtech.misslaura.booking.domain.ConsentSource;
import com.tigtech.misslaura.booking.domain.ContactDetails;
import com.tigtech.misslaura.booking.domain.StoredAnswer;
import com.tigtech.misslaura.booking.domain.SurveyAnswerValidator;
import com.tigtech.misslaura.booking.domain.SurveyView;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.domain.Slot;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** The client-facing booking flow: no account, a secret cancel token is the only handle on a booking. */
@Service
public class BookingService {

    static final String SLOT_TAKEN = "Sorry, that time was just taken. Please pick another time.";
    static final String BLOCKED = "Online booking is not available for you right now. Please contact the business.";

    static final int MAX_AGREED_PRICE_CENTS = 100_000_000;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final CatalogService catalog;
    private final PublicLinkService publicLinks;
    private final BookingLinkService links;
    private final ClientGroupService groups;
    private final AvailabilityService availability;
    private final ClientService clients;
    private final AppointmentRepository appointments;
    private final AppointmentEvents events;
    private final PaymentService payments;
    private final SurveyService surveys;
    private final ClientPriceService clientPrices;
    private final AppointmentRules appointmentRules;
    private final LoyaltyService loyalty;
    private final Clock clock;
    private final StaffAssignment staffAssignment;

    public BookingService(CatalogService catalog, PublicLinkService publicLinks, BookingLinkService links, ClientGroupService groups,
                          AvailabilityService availability,
                          ClientService clients, AppointmentRepository appointments, AppointmentEvents events, PaymentService payments,
                          SurveyService surveys, ClientPriceService clientPrices, AppointmentRules appointmentRules,
                          LoyaltyService loyalty, StaffAssignment staffAssignment, Clock clock) {
        this.staffAssignment = staffAssignment;
        this.loyalty = loyalty;
        this.surveys = surveys;
        this.clientPrices = clientPrices;
        this.appointmentRules = appointmentRules;
        this.catalog = catalog;
        this.publicLinks = publicLinks;
        this.links = links;
        this.groups = groups;
        this.availability = availability;
        this.clients = clients;
        this.appointments = appointments;
        this.events = events;
        this.payments = payments;
        this.clock = clock;
    }

    /**
     * Books a public appointment through a booking link. The link is checked again inside this transaction (every
     * use counts against it), then the slot, and the database refuses an overlapping appointment on the same calendar
     * even if two requests race past the check. A client who may not book online gets one clear refusal whatever
     * link she uses.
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

        PublicLinkService.Resolved resolved = publicLinks.resolve(command.linkSlug());
        if (clients.isBlocked(phone, email)) {
            throw ApplicationException.forbidden(BLOCKED);
        }
        PublicLinkService.Selection selection = publicLinks.select(resolved, command.serviceId());
        Slot slot = availability.freeSlotAt(publicLinks.query(resolved, selection, command.staffId()), command.startAt())
                .orElseThrow(() -> ApplicationException.conflict(SLOT_TAKEN));
        EffectiveBookingRules form = resolved.rules();
        Integer agreedPrice = agreedPriceOf(form, command.agreedPriceCents());
        SurveyView survey = form.surveyId() == null ? null : surveys.forClient(form.surveyId());
        Map<UUID, StoredAnswer> answers = SurveyAnswerValidator.validate(survey, command.answers());

        PaymentMode paymentMode = paymentModeOf(publicLinks.paymentModes(form), command.paymentMode());

        links.recordBooking(resolved.context().link().id());

        ClientGroupView group = resolved.context().group();
        OfferedService offered = clientPrices.apply(selection.service(), resolved.client(), ClientIdentity.PERSONAL_LINK);
        boolean emailAlreadyOnRecord = resolved.client().isEmpty() && clients.match(phone, email).map(c -> c.getEmail() != null).orElse(false);
        ClientEntity client = resolved.client().map(c -> clients.complete(c, phone, email, group.id()))
                .orElseGet(() -> clients.findOrCreate(fullName, phone, email, null, group.id()));
        if (Boolean.TRUE.equals(command.marketingConsent())) {
            clients.grantConsent(client, ConsentSource.BOOKING_FORM);
        }
        String language = Languages.supportedOrNull(command.language());
        if (language != null) {
            client.setLanguage(language);
        }
        int deposit = offered == null ? 0 : offered.depositCents();
        AppointmentEntity appointment = new AppointmentEntity();
        appointment.setServiceId(offered == null ? null : offered.service().id());
        appointment.setServiceName(offered == null ? resolved.context().link().name() : offered.service().name());
        appointment.setCalendarId(group.calendarId());
        appointment.setGroupId(group.id());
        appointment.setBookingLinkId(resolved.context().link().id());
        appointment.setClient(client);
        staffAssignment.assign(appointment, slot.staffId());
        appointment.place(slot.start(), slot.end(),
                Duration.ofMinutes(resolved.rules().bufferMinutes()));
        boolean needsOnlineDeposit = paymentMode == PaymentMode.ONLINE && deposit > 0 && payments.onlineEnabled();
        appointment.setStatus(needsOnlineDeposit ? AppointmentStatus.AWAITING_PAYMENT : AppointmentStatus.CONFIRMED);
        appointment.setDepositCents(deposit);
        if (needsOnlineDeposit) {
            appointment.setPaymentExpiresAt(clock.instant().plus(payments.hold()));
        }
        appointment.setPriceCents(offered == null ? 0 : offered.priceCents());
        appointment.setAgreedPriceCents(agreedPrice);
        appointment.setAnswerMap(answers);
        appointment.setPaymentMode(paymentMode);
        appointment.setClientNotes(blankToNull(command.notes()));
        appointment.setSource(AppointmentSource.PUBLIC);
        appointment.setLoyaltyVisible(resolved.client().isPresent() || emailAlreadyOnRecord);
        appointment.setCancelToken(newCancelToken());
        try {
            appointments.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            throw ApplicationException.conflict(SLOT_TAKEN);
        }
        if (needsOnlineDeposit) {
            payments.startCheckout(appointment, offered.service().currency());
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
        AppointmentStatus before = appointment.getStatus();
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancelledAt(clock.instant());
        appointments.save(appointment);
        loyalty.onStatusChanged(appointment, before, AppointmentStatus.CANCELLED);
        events.cancelled(appointment, true);
        return summarize(appointment);
    }

    /** The agreed price the form asked for (the server decides whether it was asked), or null when it was not. */
    static Integer agreedPriceOf(EffectiveBookingRules form, Integer sent) {
        if (!form.askAgreedPrice()) {
            return null;
        }
        if (sent == null || sent <= 0) {
            throw ApplicationException.badRequest("Please enter the agreed price.");
        }
        if (sent > MAX_AGREED_PRICE_CENTS) {
            throw ApplicationException.badRequest("That price is too high.");
        }
        return sent;
    }

    /** With one way to pay the client has no choice; with several she must pick one of them. */
    static PaymentMode paymentModeOf(Set<PaymentMode> offered, PaymentMode chosen) {
        if (offered.size() == 1) {
            return offered.iterator().next();
        }
        if (chosen == null) {
            throw ApplicationException.badRequest("Please choose how you will pay.");
        }
        if (!offered.contains(chosen)) {
            throw ApplicationException.badRequest("That way of paying is not available.");
        }
        return chosen;
    }

    private AppointmentSummary decoy(PublicBookingCommand command) {
        Instant start = command.startAt() == null ? clock.instant() : command.startAt();
        ServiceView service = command.serviceId() == null ? null : catalog.findById(command.serviceId()).orElse(null);
        int minutes = service == null ? 60 : service.durationMinutes();
        AppointmentView view = new AppointmentView(null, null, service == null ? "Appointment" : service.name(), null,
                command.fullName(), command.phone(), command.email(), start, start.plus(Duration.ofMinutes(minutes)),
                AppointmentStatus.CONFIRMED, service == null ? 0 : service.priceCents(), command.notes(), null,
                newCancelToken(), AppointmentSource.PUBLIC, null, clock.instant(), 0, 0, null, null, null, null, null, Map.of(), null, List.of(), null, null, null);
        return new AppointmentSummary(view, service == null ? "PLN" : service.currency(), true, null, null, true);
    }

    AppointmentSummary summarize(AppointmentEntity appointment) {
        AppointmentView view = appointment.toView();
        String currency = catalog.findById(view.serviceId()).map(ServiceView::currency).orElse("PLN");
        Optional<String> blocked = blockedReason(appointment);
        EffectiveBookingRules effective = rulesOf(appointment);
        boolean settled = view.paidCents() > 0 && view.paidCents() >= view.totalCents();
        String instructions = view.paymentMode() == PaymentMode.MANUAL && !settled ? effective.manualPaymentInstructions() : null;
        BookingLinkView link = appointmentRules.link(appointment);
        ClientGroupView group = appointmentRules.group(appointment);
        return new AppointmentSummary(view, currency, blocked.isEmpty(), blocked.orElse(null),
                payments.openCheckoutUrl(appointment).orElse(null), effective.showPrices(), instructions,
                SurveyAnswerValidator.summaryLines(appointment.answerMap()), effective.cancellationNoticeHours(),
                link != null ? link.name() : group != null ? group.name() : null);
    }

    private Optional<String> blockedReason(AppointmentEntity appointment) {
        return CancellationPolicy.blockedReason(appointment.getStatus(), appointment.getStartAt(), clock.instant(),
                cancellationNoticeHours(appointment));
    }

    /** The notice she asked for: the group's, link's and client's rules in force, falling back to the business default. */
    int cancellationNoticeHours(AppointmentEntity appointment) {
        return rulesOf(appointment).cancellationNoticeHours();
    }

    private EffectiveBookingRules rulesOf(AppointmentEntity appointment) {
        return appointmentRules.of(appointment);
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
