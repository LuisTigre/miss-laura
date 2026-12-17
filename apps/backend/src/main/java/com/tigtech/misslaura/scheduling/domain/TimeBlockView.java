package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;
import java.util.UUID;

/** A blocked time: a holiday, a day off or a blocked hour. */
public record TimeBlockView(UUID id, Instant startAt, Instant endAt, String reason) {
}
