package com.tigtech.misslaura.scheduling.domain;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A staff member as the owner saves them. */
public record StaffCommand(String name, String color, boolean active, int sortOrder, boolean allServices, Set<UUID> serviceIds,
                           List<WeeklyRange> hours) {
}
