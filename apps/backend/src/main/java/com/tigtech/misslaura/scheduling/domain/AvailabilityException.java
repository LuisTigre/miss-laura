package com.tigtech.misslaura.scheduling.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * A date-specific change to a staff member's weekly schedule. {@code start} and {@code end} are empty for a
 * {@link ExceptionKind#DAY_OFF} and set for the other kinds.
 */
public record AvailabilityException(
        UUID id,
        UUID staffId,
        LocalDate date,
        ExceptionKind kind,
        LocalTime start,
        LocalTime end,
        String reason
) {

    public AvailabilityException {
        if (kind == ExceptionKind.DAY_OFF) {
            if (start != null || end != null) {
                throw new IllegalArgumentException("a day off has no hours");
            }
        } else if (start == null || end == null || !end.isAfter(start)) {
            throw new IllegalArgumentException("hours need a start and a later end");
        }
    }

    public static AvailabilityException dayOff(LocalDate date) {
        return new AvailabilityException(null, null, date, ExceptionKind.DAY_OFF, null, null, null);
    }

    public static AvailabilityException customHours(LocalDate date, LocalTime start, LocalTime end) {
        return new AvailabilityException(null, null, date, ExceptionKind.CUSTOM_HOURS, start, end, null);
    }

    public static AvailabilityException extraShift(LocalDate date, LocalTime start, LocalTime end) {
        return new AvailabilityException(null, null, date, ExceptionKind.EXTRA_SHIFT, start, end, null);
    }

    DayRange range() {
        return new DayRange(start, end);
    }
}
