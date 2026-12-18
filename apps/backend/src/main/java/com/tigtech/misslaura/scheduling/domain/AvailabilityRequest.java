package com.tigtech.misslaura.scheduling.domain;

import com.tigtech.misslaura.catalog.domain.SchedulingMode;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * Everything the engine needs, as plain data: it knows nothing about group names or calendars. {@code from} and
 * {@code to} are inclusive dates in the business time zone. {@code now} is passed in: the engine never reads the clock.
 *
 * <p>{@code fixedSlots} are ranges: a booking on one holds the whole range. Start times that come without an end
 * (date overrides and a link's own times) hold the requested duration.
 *
 * <p>{@code overrides} are the date overrides that apply to the group (its own and the all-groups ones).
 * {@code linkStartTimes} are start times a single booking link adds for a date (a personal link for one client);
 * they replace that date's fixed slots. {@code blocks} are the time off of the whole business and of the calendar,
 * {@code appointments} the ones holding a time on that calendar.
 */
public record AvailabilityRequest(
        LocalDate from,
        LocalDate to,
        int durationMinutes,
        SchedulingMode mode,
        List<WeeklyRange> fixedSlots,
        List<WeeklyRange> openWindows,
        List<SlotOverride> overrides,
        Map<LocalDate, List<LocalTime>> linkStartTimes,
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
        fixedSlots = List.copyOf(fixedSlots);
        openWindows = List.copyOf(openWindows);
        overrides = List.copyOf(overrides);
        linkStartTimes = Map.copyOf(linkStartTimes);
        blocks = List.copyOf(blocks);
        appointments = List.copyOf(appointments);
    }
}
