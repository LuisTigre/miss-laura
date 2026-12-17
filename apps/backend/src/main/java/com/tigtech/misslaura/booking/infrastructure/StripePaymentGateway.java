package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.PaymentException;
import com.tigtech.misslaura.booking.domain.PaymentGateway;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/**
 * Stripe Checkout over plain REST (https://docs.stripe.com/api/checkout/sessions). Which payment methods appear
 * (BLIK, cards, Przelewy24) is chosen in the Stripe Dashboard, not here.
 */
public class StripePaymentGateway implements PaymentGateway {

    static final Duration SIGNATURE_TOLERANCE = Duration.ofMinutes(5);

    private final RestClient client;
    private final String webhookSecret;
    private final JsonMapper json = JsonMapper.builder().build();

    public StripePaymentGateway(RestClient.Builder builder, String baseUrl, String secretKey, String webhookSecret) {
        this.client = builder.baseUrl(baseUrl).defaultHeader("Authorization", "Bearer " + secretKey).build();
        this.webhookSecret = webhookSecret;
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public CheckoutSession createCheckout(CheckoutRequest r) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("mode", "payment");
        form.add("success_url", r.successUrl());
        form.add("cancel_url", r.cancelUrl());
        form.add("client_reference_id", r.appointmentId().toString());
        form.add("metadata[appointment_id]", r.appointmentId().toString());
        if (r.customerEmail() != null && !r.customerEmail().isBlank()) {
            form.add("customer_email", r.customerEmail());
        }
        form.add("expires_at", String.valueOf(r.expiresAt().getEpochSecond()));
        form.add("line_items[0][quantity]", "1");
        form.add("line_items[0][price_data][currency]", r.currency().toLowerCase(Locale.ROOT));
        form.add("line_items[0][price_data][unit_amount]", String.valueOf(r.amountCents()));
        form.add("line_items[0][price_data][product_data][name]", r.description());
        JsonNode body = call(() -> client.post().uri("/v1/checkout/sessions").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().body(String.class));
        String id = body.path("id").asString("");
        String url = body.path("url").asString("");
        if (id.isEmpty() || url.isEmpty()) {
            throw new PaymentException("Stripe did not return a checkout page.");
        }
        return new CheckoutSession(id, url);
    }

    @Override
    public Optional<CheckoutState> fetch(String sessionId) {
        try {
            JsonNode body = call(() -> client.get().uri("/v1/checkout/sessions/{id}", sessionId).retrieve().body(String.class));
            return Optional.of(new CheckoutState("paid".equals(body.path("payment_status").asString("")),
                    "expired".equals(body.path("status").asString("")), body.path("amount_total").asInt(0)));
        } catch (PaymentException e) {
            return Optional.empty();
        }
    }

    @Override
    public void expire(String sessionId) {
        try {
            call(() -> client.post().uri("/v1/checkout/sessions/{id}/expire", sessionId).retrieve().body(String.class));
        } catch (PaymentException ignored) {
            // Already paid or expired: nothing left to close.
        }
    }

    @Override
    public PaymentWebhookEvent parseWebhook(String payload, String signatureHeader, Instant now) {
        verifySignature(payload, signatureHeader, now);
        JsonNode event;
        try {
            event = json.readTree(payload);
        } catch (RuntimeException e) {
            throw new PaymentException("Unreadable webhook body.", e);
        }
        String type = event.path("type").asString("");
        JsonNode session = event.path("data").path("object");
        String sessionId = session.path("id").asString("");
        int amount = session.path("amount_total").asInt(0);
        boolean paid = "paid".equals(session.path("payment_status").asString(""));
        return switch (type) {
            case "checkout.session.completed", "checkout.session.async_payment_succeeded" ->
                    new PaymentWebhookEvent(paid ? WebhookType.PAID : WebhookType.IGNORED, sessionId, amount);
            case "checkout.session.expired" -> new PaymentWebhookEvent(WebhookType.EXPIRED, sessionId, amount);
            default -> new PaymentWebhookEvent(WebhookType.IGNORED, sessionId, amount);
        };
    }

    /** Stripe signs "timestamp.payload" with the endpoint secret (header: t=...,v1=...). */
    private void verifySignature(String payload, String header, Instant now) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new PaymentException("Webhook secret is not configured.");
        }
        if (header == null || header.isBlank()) {
            throw new PaymentException("Missing signature.");
        }
        String timestamp = null;
        java.util.List<String> signatures = new java.util.ArrayList<>();
        for (String part : header.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2 && pair[0].equals("t")) {
                timestamp = pair[1];
            } else if (pair.length == 2 && pair[0].equals("v1")) {
                signatures.add(pair[1]);
            }
        }
        if (timestamp == null || signatures.isEmpty()) {
            throw new PaymentException("Malformed signature.");
        }
        long seconds;
        try {
            seconds = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new PaymentException("Malformed signature.");
        }
        if (Duration.between(Instant.ofEpochSecond(seconds), now).abs().compareTo(SIGNATURE_TOLERANCE) > 0) {
            throw new PaymentException("The signature is too old.");
        }
        byte[] expected = sign(timestamp + "." + payload);
        for (String candidate : signatures) {
            try {
                if (MessageDigest.isEqual(expected, HexFormat.of().parseHex(candidate))) {
                    return;
                }
            } catch (IllegalArgumentException ignored) {
                // Not hex: cannot match.
            }
        }
        throw new PaymentException("The signature does not match.");
    }

    byte[] sign(String signedPayload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(signedPayload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new PaymentException("Could not check the signature.", e);
        }
    }

    private JsonNode call(java.util.function.Supplier<String> request) {
        try {
            String body = request.get();
            return json.readTree(body == null ? "{}" : body);
        } catch (RestClientException e) {
            throw new PaymentException("Stripe did not accept the request: " + e.getMessage(), e);
        } catch (tools.jackson.core.JacksonException e) {
            throw new PaymentException("Stripe sent something unreadable.", e);
        }
    }
}
