package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything the engine needs. {@code from} and {@code to} are inclusive dates in the business time zone.
 * {@code weeklyHours} is the fixed weekly base schedule and {@code exceptions} adjust it per date (see {@link WorkingSchedule}).
 * {@code now} is passed in: the engine never reads the clock.
 */
public record AvailabilityRequest(
        LocalDate from,
        LocalDate to,
        int durationMinutes,
        List<WeeklyRange> weeklyHours,
        List<AvailabilityException> exceptions,
        List<TimeRange> blocks,
        List<TimeRange> appointments,
        AvailabilityRules rules,
        Instant now
) {

    /** A request without date-specific exceptions: only the weekly base schedule applies. */
    public AvailabilityRequest(LocalDate from, LocalDate to, int durationMinutes, List<WeeklyRange> weeklyHours,
                               List<TimeRange> blocks, List<TimeRange> appointments, AvailabilityRules rules, Instant now) {
        this(from, to, durationMinutes, weeklyHours, List.of(), blocks, appointments, rules, now);
    }

    public AvailabilityRequest {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("to must not be before from");
        }
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("durationMinutes must be positive");
        }
        weeklyHours = List.copyOf(weeklyHours);
        exceptions = List.copyOf(exceptions);
        blocks = List.copyOf(blocks);
        appointments = List.copyOf(appointments);
    }

    public WorkingSchedule schedule() {
        return new WorkingSchedule(weeklyHours, exceptions);
    }
}
