package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;

/** A bookable time: from {@code start} to {@code end}, without the buffer. A fixed slot ends where its range ends. */
public record Slot(Instant start, Instant end) {
}
