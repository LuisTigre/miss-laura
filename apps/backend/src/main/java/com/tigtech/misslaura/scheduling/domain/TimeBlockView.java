package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;
import java.util.UUID;

/** Time off: a holiday, a day off or a blocked hour. {@code calendarId} null closes the whole business. */
public record TimeBlockView(UUID id, Instant startAt, Instant endAt, String reason, UUID calendarId) {
}
