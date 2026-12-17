package com.tigtech.misslaura.booking.api;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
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
        String website
) {
}
