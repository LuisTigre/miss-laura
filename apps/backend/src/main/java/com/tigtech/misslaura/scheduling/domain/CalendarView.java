package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;
import java.util.UUID;

/** A person or team that can take one appointment at a time. */
public record CalendarView(UUID id, String name, String color, boolean active, int sortOrder, Instant createdAt) {
}
