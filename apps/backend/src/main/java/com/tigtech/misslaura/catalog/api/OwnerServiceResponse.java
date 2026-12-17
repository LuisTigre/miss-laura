package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.domain.ServiceView;

import java.util.UUID;

public record OwnerServiceResponse(
        UUID id,
        String name,
        String slug,
        String description,
        int durationMinutes,
        int priceCents,
        int depositCents,
        String currency,
        String color,
        boolean active,
        int sortOrder
) {

    static OwnerServiceResponse from(ServiceView s) {
        return new OwnerServiceResponse(s.id(), s.name(), s.slug(), s.description(), s.durationMinutes(),
                s.priceCents(), s.depositCents(), s.currency(), s.color(), s.active(), s.sortOrder());
    }
}
