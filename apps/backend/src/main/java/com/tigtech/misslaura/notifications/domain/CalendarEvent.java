package com.tigtech.misslaura.notifications.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

/** One appointment as it should appear in the owner's calendar. */
public record CalendarEvent(UUID appointmentId, String summary, String description, Instant startAt, Instant endAt, ZoneId zone) {
}
