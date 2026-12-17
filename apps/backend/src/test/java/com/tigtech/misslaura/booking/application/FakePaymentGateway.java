package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.PaymentException;
import com.tigtech.misslaura.booking.domain.PaymentGateway;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A payment provider for tests. Webhook bodies look like "paid:SESSION:AMOUNT" or "expired:SESSION" and must be
 * sent with the signature "valid".
 */
public class FakePaymentGateway implements PaymentGateway {

    public boolean enabled = true;
    public boolean failCheckout;
    public final List<CheckoutRequest> checkouts = new ArrayList<>();
    public final List<String> expired = new ArrayList<>();
    public final Map<String, CheckoutState> states = new HashMap<>();

    public void reset() {
        enabled = true;
        failCheckout = false;
        checkouts.clear();
        expired.clear();
        states.clear();
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public CheckoutSession createCheckout(CheckoutRequest request) {
        if (failCheckout) {
            throw new PaymentException("Stripe is down");
        }
        checkouts.add(request);
        String id = "cs_test_" + checkouts.size();
        return new CheckoutSession(id, "https://checkout.example/pay/" + id);
    }

    @Override
    public Optional<CheckoutState> fetch(String sessionId) {
        return Optional.ofNullable(states.get(sessionId));
    }

    @Override
    public void expire(String sessionId) {
        expired.add(sessionId);
    }

    @Override
    public PaymentWebhookEvent parseWebhook(String payload, String signatureHeader, Instant now) {
        if (!"valid".equals(signatureHeader)) {
            throw new PaymentException("The signature does not match.");
        }
        String[] parts = payload.split(":");
        return switch (parts[0]) {
            case "paid" -> new PaymentWebhookEvent(WebhookType.PAID, parts[1], Integer.parseInt(parts[2]));
            case "expired" -> new PaymentWebhookEvent(WebhookType.EXPIRED, parts[1], 0);
            default -> new PaymentWebhookEvent(WebhookType.IGNORED, parts[1], 0);
        };
    }
}
