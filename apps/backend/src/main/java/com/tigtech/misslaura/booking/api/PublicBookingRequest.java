package com.tigtech.misslaura.booking.api;

import io.swagger.v3.oas.annotations.media.Schema;

import com.tigtech.misslaura.catalog.domain.PaymentMode;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record PublicBookingRequest(
        @Schema(description = "Slug of the booking link the client is using", example = "afro-braids-k3m9x2")
        String linkSlug,
        @Schema(description = "The chosen service; needed only when the link lets the client choose, ignored otherwise")
        UUID serviceId,
        @Schema(description = "Start of the chosen slot, exactly as returned by /api/public/availability", example = "2027-01-05T08:00:00Z")
        Instant startAt,
        String fullName,
        @Schema(description = "Phone or email is required (at least one)")
        String phone,
        String email,
        String notes,
        @Schema(description = "Honeypot: must stay empty. A filled value is treated as a bot and nothing is saved.")
        String website,
        @Schema(description = "The price agreed beforehand, in cents; required when the link asks for it, ignored otherwise")
        Integer agreedPriceCents,
        @Schema(description = "Survey answers: question id to the answer (a string, a number, a boolean or a list of strings for multiple choice)")
        Map<String, Object> answers,
        @Schema(description = "How the client pays; needed when the link offers more than one way")
        PaymentMode paymentMode,
        @Schema(description = "The optional, unticked-by-default box: the client agrees to hear about offers and news. Ticking it records consent; leaving it unticked changes nothing.")
        Boolean marketingConsent,
        @Schema(description = "The staff member the client chose; only when the link lets her choose (staffChoice CLIENT_CHOOSES). Null: anyone free.")
        UUID staffId,
        @Schema(description = "The language the client booked in: en, pt or pl. Her emails are written in it.", example = "pl")
        String language
) {
}
