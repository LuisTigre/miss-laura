package com.tigtech.misslaura.catalog.application;

/** The editable fields of a service. A blank slug is generated from the name. */
public record ServiceCommand(
        String name,
        String slug,
        String description,
        int durationMinutes,
        int priceCents,
        String currency,
        String color,
        boolean active
) {
}
