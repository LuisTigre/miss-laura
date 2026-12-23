package com.tigtech.misslaura.scheduling.domain;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A staff member. {@code serviceIds} is empty when {@code allServices}; {@code hours} empty means they follow the
 * business's hours.
 */
public record StaffView(UUID id, String name, String color, boolean active, int sortOrder, boolean allServices,
                        Set<UUID> serviceIds, List<WeeklyRange> hours) {

    public StaffView {
        serviceIds = Set.copyOf(serviceIds);
        hours = List.copyOf(hours);
    }

    /** True when they do this service (a booking without a service, such as a time-only link, fits anyone). */
    public boolean does(UUID serviceId) {
        return allServices || serviceId == null || serviceIds.contains(serviceId);
    }
}
