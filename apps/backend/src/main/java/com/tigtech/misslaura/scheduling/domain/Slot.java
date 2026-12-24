package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;

/**
 * A bookable time: from {@code start} to {@code end}, without the buffer. A fixed slot ends where its range ends.
 * {@code staffId} is the staff member a booking at this time gets, or null when the business has none.
 */
public record Slot(Instant start, Instant end, java.util.UUID staffId) {

    public Slot(Instant start, Instant end) {
        this(start, end, null);
    }
}
