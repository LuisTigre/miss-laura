package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.catalog.domain.PaymentMode;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record PublicBookingCommand(
        String linkSlug,
        UUID serviceId,
        Instant startAt,
        String fullName,
        String phone,
        String email,
        String notes,
        String website,
        Integer agreedPriceCents,
        Map<String, Object> answers,
        PaymentMode paymentMode,
        Boolean marketingConsent,
        UUID staffId,
        String language
) {

    public PublicBookingCommand(String linkSlug, UUID serviceId, Instant startAt, String fullName, String phone, String email, String notes,
                                String website, Integer agreedPriceCents, Map<String, Object> answers, PaymentMode paymentMode,
                                Boolean marketingConsent, UUID staffId) {
        this(linkSlug, serviceId, startAt, fullName, phone, email, notes, website, agreedPriceCents, answers, paymentMode, marketingConsent,
                staffId, null);
    }

    public PublicBookingCommand(String linkSlug, UUID serviceId, Instant startAt, String fullName, String phone, String email, String notes,
                                String website, Integer agreedPriceCents, Map<String, Object> answers, PaymentMode paymentMode,
                                Boolean marketingConsent) {
        this(linkSlug, serviceId, startAt, fullName, phone, email, notes, website, agreedPriceCents, answers, paymentMode, marketingConsent, null, null);
    }

    /** A booking with no agreed price, survey answers, payment choice or marketing consent. */
    public PublicBookingCommand(String linkSlug, UUID serviceId, Instant startAt, String fullName, String phone, String email,
                                String notes, String website) {
        this(linkSlug, serviceId, startAt, fullName, phone, email, notes, website, null, null, null, null, null, null);
    }
}
