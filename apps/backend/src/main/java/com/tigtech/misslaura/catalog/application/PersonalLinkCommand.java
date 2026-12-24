package com.tigtech.misslaura.catalog.application;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A link tied to one client. {@code maxBookings} defaults to 1. {@code startTimes} adds start times for single
 * dates (for example "Saturday 14:00 only for Ama"); they still respect the calendar's occupancy and time off.
 */
public record PersonalLinkCommand(
        UUID groupId,
        UUID clientId,
        String name,
        Instant expiresAt,
        Integer maxBookings,
        Set<UUID> serviceIds,
        String note,
        Map<LocalDate, List<LocalTime>> startTimes
) {
}
