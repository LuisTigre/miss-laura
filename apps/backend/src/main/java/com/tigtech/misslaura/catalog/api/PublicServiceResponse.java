package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.domain.ServiceView;

public record PublicServiceResponse(
        String slug,
        String name,
        String description,
        int durationMinutes,
        int priceCents,
        String currency,
        String color
) {

    static PublicServiceResponse from(ServiceView service) {
        return new PublicServiceResponse(service.slug(), service.name(), service.description(),
                service.durationMinutes(), service.priceCents(), service.currency(), service.color());
    }
}
