package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything the engine needs. {@code from} and {@code to} are inclusive dates in the business time zone.
 * {@code now} is passed in: the engine never reads the clock.
 */
public record AvailabilityRequest(
        LocalDate from,
        LocalDate to,
        int durationMinutes,
        List<WeeklyRange> weeklyHours,
        List<TimeRange> blocks,
        List<TimeRange> appointments,
        AvailabilityRules rules,
        Instant now
) {

    public AvailabilityRequest {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("to must not be before from");
        }
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("durationMinutes must be positive");
        }
        weeklyHours = List.copyOf(weeklyHours);
        blocks = List.copyOf(blocks);
        appointments = List.copyOf(appointments);
    }
}
