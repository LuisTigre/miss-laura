package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Port for taking a deposit online. The implementation talks to Stripe Checkout. */
public interface PaymentGateway {

    /** False when no payment account is set up; deposits are then collected by the owner and marked paid by hand. */
    boolean enabled();

    CheckoutSession createCheckout(CheckoutRequest request) throws PaymentException;

    /** Asks the provider how a checkout stands, so the booking page can catch up if the webhook is late. */
    Optional<CheckoutState> fetch(String sessionId) throws PaymentException;

    /** Closes a checkout so it cannot be paid any more. Best effort. */
    void expire(String sessionId);

    /** Checks the signature and reads a webhook call. Throws when it cannot be trusted. */
    PaymentWebhookEvent parseWebhook(String payload, String signatureHeader, Instant now) throws PaymentException;

    record CheckoutRequest(UUID appointmentId, int amountCents, String currency, String description, String customerEmail,
                           String successUrl, String cancelUrl, Instant expiresAt) {
    }

    record CheckoutSession(String id, String url) {
    }

    record CheckoutState(boolean paid, boolean expired, int amountCents) {
    }

    enum WebhookType { PAID, EXPIRED, IGNORED }

    record PaymentWebhookEvent(WebhookType type, String sessionId, int amountCents) {
    }
}
