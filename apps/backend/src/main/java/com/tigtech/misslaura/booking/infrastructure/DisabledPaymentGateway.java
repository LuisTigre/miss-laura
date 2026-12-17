package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.PaymentException;
import com.tigtech.misslaura.booking.domain.PaymentGateway;

import java.time.Instant;
import java.util.Optional;

/** Stands in until STRIPE_SECRET_KEY is set. */
public class DisabledPaymentGateway implements PaymentGateway {

    @Override
    public boolean enabled() {
        return false;
    }

    @Override
    public CheckoutSession createCheckout(CheckoutRequest request) {
        throw new PaymentException("Online payments are not set up.");
    }

    @Override
    public Optional<CheckoutState> fetch(String sessionId) {
        return Optional.empty();
    }

    @Override
    public void expire(String sessionId) {
    }

    @Override
    public PaymentWebhookEvent parseWebhook(String payload, String signatureHeader, Instant now) {
        throw new PaymentException("Online payments are not set up.");
    }
}
