package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;

/** A bookable start time. {@code end} is the end of the service itself, without the buffer. */
public record Slot(Instant start, Instant end) {
}
