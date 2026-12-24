package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.SchedulingMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OwnerServiceRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 80) String slug,
        String description,
        @Min(1) @Max(1440) int durationMinutes,
        @Min(0) int priceCents,
        @Min(0) Integer depositCents,
        @Size(max = 3) String currency,
        @Size(max = 7) String color,
        boolean active,
        SchedulingMode schedulingMode,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Addresses from POST /api/owner/images (kind service), the card's photo first; leave out to keep the current photos")
        @Size(max = 6) java.util.List<@Size(max = 500) String> photoUrls
) {

    ServiceCommand toCommand() {
        return new ServiceCommand(name, slug, description, durationMinutes, priceCents, depositCents == null ? 0 : depositCents, currency, color, active, schedulingMode, photoUrls);
    }
}
