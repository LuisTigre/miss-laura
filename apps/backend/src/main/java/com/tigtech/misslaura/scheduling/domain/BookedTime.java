package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;
import java.util.UUID;

/** An appointment holding its time, [start, end) without the buffer. {@code staffId} is null when nobody is assigned. */
public record BookedTime(Instant start, Instant end, UUID staffId) {

    public BookedTime {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end must be after start");
        }
    }

    public BookedTime(Instant start, Instant end) {
        this(start, end, null);
    }
}
