package com.tigtech.misslaura.catalog.domain;

import java.util.List;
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
        int sortOrder,
        /* Public addresses of its photos, the card's picture first; empty for none. */
        List<String> photoUrls
) {

    public ServiceView {
        photoUrls = photoUrls == null ? List.of() : List.copyOf(photoUrls);
    }

    public ServiceView(UUID id, String name, String slug, String description, int durationMinutes, int priceCents,
                       int depositCents, String currency, String color, SchedulingMode schedulingMode, boolean active, int sortOrder) {
        this(id, name, slug, description, durationMinutes, priceCents, depositCents, currency, color, schedulingMode, active,
                sortOrder, List.of());
    }
}
