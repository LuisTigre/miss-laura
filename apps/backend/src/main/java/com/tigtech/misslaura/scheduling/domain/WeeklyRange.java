package com.tigtech.misslaura.scheduling.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** One working range on a weekday, as wall-clock times in the business time zone. */
public record WeeklyRange(DayOfWeek day, LocalTime start, LocalTime end) {

    public WeeklyRange {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end must be after start");
        }
    }
}
