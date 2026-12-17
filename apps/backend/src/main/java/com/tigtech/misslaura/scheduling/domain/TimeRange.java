package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;

/** A half-open span of time, [start, end). Used for blocked times and booked appointments. */
public record TimeRange(Instant start, Instant end) {

    public TimeRange {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end must be after start");
        }
    }

    public boolean overlaps(Instant otherStart, Instant otherEnd) {
        return start.isBefore(otherEnd) && otherStart.isBefore(end);
    }
}
