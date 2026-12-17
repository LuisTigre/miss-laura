package com.tigtech.misslaura.scheduling.domain;

import java.time.LocalTime;

/** A working range inside one date, as wall-clock times in the business time zone. */
public record DayRange(LocalTime start, LocalTime end) {

    public DayRange {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end must be after start");
        }
    }
}
