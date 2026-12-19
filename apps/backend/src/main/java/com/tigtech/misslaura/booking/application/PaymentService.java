package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.PaymentException;
import com.tigtech.misslaura.booking.domain.PaymentGateway;
import com.tigtech.misslaura.booking.domain.PaymentGateway.CheckoutRequest;
import com.tigtech.misslaura.booking.domain.PaymentGateway.CheckoutSession;
import com.tigtech.misslaura.booking.domain.PaymentGateway.CheckoutState;
import com.tigtech.misslaura.booking.domain.PaymentGateway.PaymentWebhookEvent;
import com.tigtech.misslaura.booking.domain.PaymentProvider;
import com.tigtech.misslaura.booking.domain.PaymentStatus;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.PaymentEntity;
import com.tigtech.misslaura.booking.infrastructure.PaymentRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.identity.application.TenantDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Deposits. With a Stripe account connected, an online booking holds its slot while the client pays on Stripe's
 * page; without one, the deposit is just noted and the owner marks it paid by hand.
 */
@Service
public class PaymentService {

    /** Stripe does not accept a checkout that lives shorter than this. */
    private static final Duration STRIPE_MINIMUM_LIFETIME = Duration.ofMinutes(30);
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final AppointmentRepository appointments;
    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final TenantDirectory tenants;
    private final AppointmentEvents events;
    private final Clock clock;
    private final String publicUrl;
    private final Duration hold;

    public PaymentService(AppointmentRepository appointments, PaymentRepository payments, PaymentGateway gateway,
                          TenantDirectory tenants, AppointmentEvents events, Clock clock,
                          @Value("${app.public-url:http://localhost:5175}") String publicUrl,
                          @Value("${app.payments.hold-minutes:30}") int holdMinutes) {
        this.appointments = appointments;
        this.payments = payments;
        this.gateway = gateway;
        this.tenants = tenants;
        this.events = events;
        this.clock = clock;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
        this.hold = Duration.ofMinutes(Math.max(1, holdMinutes));
    }

    /** Online deposits (Stripe) are only set up for the first business for now; the others mark deposits paid by hand. */
    public boolean onlineEnabled() {
        return gateway.enabled() && tenants.currentIsLegacy();
    }

    /** How long an unpaid online booking keeps its time. */
    public Duration hold() {
        return hold;
    }

    /** Opens a checkout page for a booking that is waiting for its deposit and remembers it. */
    String startCheckout(AppointmentEntity appointment, String currency) {
        Instant now = clock.instant();
        Instant stripeExpiry = now.plus(hold.compareTo(STRIPE_MINIMUM_LIFETIME) > 0 ? hold : STRIPE_MINIMUM_LIFETIME).plusSeconds(60);
        CheckoutSession session;
        try {
            session = gateway.createCheckout(new CheckoutRequest(appointment.getId(), appointment.getDepositCents(), currency,
                    "Deposit: " + appointment.getServiceName(), appointment.getClient().getEmail(),
                    publicUrl + "/booking/" + appointment.getCancelToken() + "?paid=1",
                    publicUrl + "/booking/" + appointment.getCancelToken(), stripeExpiry));
        } catch (PaymentException e) {
            log.warn("Could not open a checkout for appointment {}: {}", appointment.getId(), e.getMessage());
            throw ApplicationException.unavailable("We could not start the payment. Please try again in a moment.");
        }
        PaymentEntity payment = new PaymentEntity();
        payment.setAppointmentId(appointment.getId());
        payment.setProvider(PaymentProvider.STRIPE);
        payment.setProviderSessionId(session.id());
        payment.setAmountCents(appointment.getDepositCents());
        payment.setCurrency(currency);
        payment.setCheckoutUrl(session.url());
        payment.setCreatedAt(clock.instant());
        payments.save(payment);
        return session.url();
    }

    /** The checkout link of a booking that is still waiting for its deposit. */
    @Transactional(readOnly = true)
    public Optional<String> openCheckoutUrl(AppointmentEntity appointment) {
        if (appointment.getStatus() != AppointmentStatus.AWAITING_PAYMENT) {
            return Optional.empty();
        }
        return payments.findByAppointmentIdAndStatus(appointment.getId(), PaymentStatus.CREATED).stream()
                .map(PaymentEntity::getCheckoutUrl).findFirst();
    }

    /**
     * Asks Stripe how the open checkout stands, so a client coming back from the payment page sees the right state
     * even when the webhook has not arrived yet (or cannot reach this server, as on a laptop).
     */
    @Transactional
    public void catchUp(AppointmentEntity appointment) {
        if (!onlineEnabled() || appointment.getStatus() != AppointmentStatus.AWAITING_PAYMENT) {
            return;
        }
        for (PaymentEntity payment : payments.findByAppointmentIdAndStatus(appointment.getId(), PaymentStatus.CREATED)) {
            Optional<CheckoutState> state = gateway.fetch(payment.getProviderSessionId());
            if (state.isPresent() && state.get().paid()) {
                applyPaid(payment, state.get().amountCents());
                return;
            }
        }
    }

    @Transactional
    public void handleWebhook(String payload, String signatureHeader) {
        PaymentWebhookEvent event;
        try {
            event = gateway.parseWebhook(payload, signatureHeader, clock.instant());
        } catch (PaymentException e) {
            throw ApplicationException.badRequest("Invalid webhook: " + e.getMessage());
        }
        Optional<PaymentEntity> payment = payments.findByProviderSessionId(event.sessionId());
        if (payment.isEmpty()) {
            return;
        }
        switch (event.type()) {
            case PAID -> applyPaid(payment.get(), event.amountCents());
            case EXPIRED -> {
                AppointmentEntity appointment = appointments.findWithClient(payment.get().getAppointmentId()).orElse(null);
                if (payment.get().getStatus() == PaymentStatus.CREATED) {
                    payment.get().setStatus(PaymentStatus.EXPIRED);
                    payments.save(payment.get());
                }
                if (appointment != null && appointment.getStatus() == AppointmentStatus.AWAITING_PAYMENT) {
                    release(appointment);
                }
            }
            case IGNORED -> {
            }
        }
    }

    /** The owner received the deposit another way (cash, BLIK to phone, transfer). */
    @Transactional
    public AppointmentEntity markPaidByOwner(UUID appointmentId) {
        AppointmentEntity appointment = appointments.findWithClient(appointmentId)
                .orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
        if (appointment.getDepositCents() <= 0 || appointment.getPaidCents() >= appointment.getDepositCents()
                || (appointment.getStatus() != AppointmentStatus.AWAITING_PAYMENT && appointment.getStatus() != AppointmentStatus.CONFIRMED)) {
            throw ApplicationException.conflict("There is no deposit waiting to be paid for this appointment.");
        }
        boolean wasWaiting = appointment.getStatus() == AppointmentStatus.AWAITING_PAYMENT;
        closeOpenCheckouts(appointment.getId());
        PaymentEntity manual = new PaymentEntity();
        manual.setAppointmentId(appointment.getId());
        manual.setProvider(PaymentProvider.MANUAL);
        manual.setAmountCents(appointment.getDepositCents());
        manual.setCurrency("PLN");
        manual.setStatus(PaymentStatus.PAID);
        manual.setCreatedAt(clock.instant());
        manual.setPaidAt(clock.instant());
        payments.save(manual);
        appointment.setPaidCents(appointment.getDepositCents());
        appointment.setPaymentExpiresAt(null);
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointments.save(appointment);
        if (wasWaiting) {
            events.confirmed(appointment);
        }
        return appointment;
    }

    /** Records that a booking paid by cash or transfer has been paid in full: everything not yet paid, up to the total. */
    @Transactional
    public AppointmentEntity markManualPaidByOwner(UUID appointmentId) {
        AppointmentEntity appointment = appointments.findWithClient(appointmentId)
                .orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
        if (appointment.getPaymentMode() != com.tigtech.misslaura.catalog.domain.PaymentMode.MANUAL) {
            throw ApplicationException.conflict("Only a booking paid by cash or transfer can be marked as paid.");
        }
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED && appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw ApplicationException.conflict("This booking cannot be marked as paid in its current state.");
        }
        int total = appointment.totalCents();
        int due = Math.max(total, appointment.getDepositCents()) - appointment.getPaidCents();
        if (due <= 0) {
            throw ApplicationException.conflict(Math.max(total, appointment.getDepositCents()) <= 0
                    ? "There is no amount to mark as paid." : "This booking is already paid.");
        }
        PaymentEntity manual = new PaymentEntity();
        manual.setAppointmentId(appointment.getId());
        manual.setProvider(PaymentProvider.MANUAL);
        manual.setAmountCents(due);
        manual.setCurrency("PLN");
        manual.setStatus(PaymentStatus.PAID);
        manual.setCreatedAt(clock.instant());
        manual.setPaidAt(clock.instant());
        payments.save(manual);
        appointment.setPaidCents(appointment.getPaidCents() + due);
        appointments.save(appointment);
        return appointment;
    }

    /** Lets go of a booking that was waiting for money: closes its checkout and frees the time. */
    @Transactional
    public void release(AppointmentEntity appointment) {
        closeOpenCheckouts(appointment.getId());
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancelledAt(clock.instant());
        appointment.setPaymentExpiresAt(null);
        appointments.save(appointment);
    }

    /** Frees every held time whose deposit did not arrive in time. Returns how many were released. */
    @Transactional
    public int releaseExpiredHolds() {
        List<AppointmentEntity> expired = appointments.findPaymentHoldsExpiredBy(clock.instant());
        int released = 0;
        for (AppointmentEntity appointment : expired) {
            catchUp(appointment);
            if (appointment.getStatus() == AppointmentStatus.AWAITING_PAYMENT) {
                release(appointment);
                released++;
            }
        }
        return released;
    }

    /** Closes the checkout pages of an appointment so nobody can pay for a booking that is gone. */
    void closeOpenCheckouts(UUID appointmentId) {
        for (PaymentEntity open : payments.findByAppointmentIdAndStatus(appointmentId, PaymentStatus.CREATED)) {
            if (open.getProviderSessionId() != null) {
                gateway.expire(open.getProviderSessionId());
            }
            open.setStatus(PaymentStatus.EXPIRED);
            payments.save(open);
        }
    }

    private void applyPaid(PaymentEntity payment, int amountCents) {
        if (payment.getStatus() == PaymentStatus.PAID || payment.getStatus() == PaymentStatus.REFUND_DUE) {
            return;
        }
        AppointmentEntity appointment = appointments.findWithClient(payment.getAppointmentId()).orElse(null);
        int amount = amountCents > 0 ? amountCents : payment.getAmountCents();
        payment.setPaidAt(clock.instant());
        if (appointment == null) {
            payment.setStatus(PaymentStatus.REFUND_DUE);
            payments.save(payment);
            return;
        }
        if (appointment.getStatus() == AppointmentStatus.AWAITING_PAYMENT) {
            payment.setStatus(PaymentStatus.PAID);
            confirmPaid(appointment, amount);
        } else if (appointment.getStatus() == AppointmentStatus.CANCELLED && restoreHold(appointment)) {
            payment.setStatus(PaymentStatus.PAID);
            confirmPaid(appointment, amount);
        } else {
            payment.setStatus(PaymentStatus.REFUND_DUE);
            appointment.setPaidCents(amount);
            appointments.save(appointment);
            log.warn("Appointment {} was paid on Stripe after its time was released: refund {} cents", appointment.getId(), amount);
        }
        payments.save(payment);
    }

    private void confirmPaid(AppointmentEntity appointment, int amountCents) {
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointment.setCancelledAt(null);
        appointment.setPaymentExpiresAt(null);
        appointment.setPaidCents(amountCents);
        appointments.save(appointment);
        events.confirmed(appointment);
    }

    /** A client paid just after their hold ran out: take the time back if nobody else has it. */
    private boolean restoreHold(AppointmentEntity appointment) {
        if (!appointments.findOverlappingExcluding(appointment.getStartAt(), appointment.getEndAt(),
                AppointmentStatus.HOLDING_SLOT, appointment.getId()).isEmpty()) {
            return false;
        }
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        try {
            appointments.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            appointment.setStatus(AppointmentStatus.CANCELLED);
            return false;
        }
        return true;
    }
}
