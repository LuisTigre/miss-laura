package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.SchedulingMode;

import java.util.List;

/** The editable fields of a service. A blank slug is generated from the name; null photos keep the current ones. */
public record ServiceCommand(
        String name,
        String slug,
        String description,
        int durationMinutes,
        int priceCents,
        int depositCents,
        String currency,
        String color,
        boolean active,
        SchedulingMode schedulingMode,
        List<String> photoUrls
) {

    public ServiceCommand {
        schedulingMode = schedulingMode == null ? SchedulingMode.FIXED_SLOTS : schedulingMode;
    }

    public ServiceCommand(String name, String slug, String description, int durationMinutes, int priceCents,
                          int depositCents, String currency, String color, boolean active, SchedulingMode schedulingMode) {
        this(name, slug, description, durationMinutes, priceCents, depositCents, currency, color, active, schedulingMode, null);
    }

    public ServiceCommand(String name, String slug, String description, int durationMinutes, int priceCents,
                          int depositCents, String currency, String color, boolean active) {
        this(name, slug, description, durationMinutes, priceCents, depositCents, currency, color, active, SchedulingMode.FIXED_SLOTS);
    }

    public ServiceCommand(String name, String slug, String description, int durationMinutes, int priceCents,
                          String currency, String color, boolean active) {
        this(name, slug, description, durationMinutes, priceCents, 0, currency, color, active, SchedulingMode.FIXED_SLOTS);
    }
}
