package com.tigtech.misslaura.scheduling.api;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record AvailabilityResponse(
        String serviceSlug,
        String timeZone,
        int durationMinutes,
        @Schema(description = "Every requested date in the business time zone, with its free start times as UTC instants (empty when none)")
        Map<LocalDate, List<Instant>> days
) {
}
