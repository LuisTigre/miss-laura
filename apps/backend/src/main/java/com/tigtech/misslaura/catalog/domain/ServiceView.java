package com.tigtech.misslaura.catalog.domain;

import java.util.UUID;

/** A service the salon offers, as the other modules see it. */
public record ServiceView(
        UUID id,
        String name,
        String slug,
        String description,
        int durationMinutes,
        int priceCents,
        int depositCents,
        String currency,
        String color,
        SchedulingMode schedulingMode,
        boolean active,
        int sortOrder
) {
}
