package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.domain.GroupServiceView;
import com.tigtech.misslaura.catalog.domain.SchedulingMode;
import com.tigtech.misslaura.catalog.domain.ServiceView;

import java.util.List;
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
        SchedulingMode schedulingMode,
        boolean active,
        int sortOrder,
        List<String> photoUrls,
        List<GroupUsage> usedBy
) {

    /** A group that offers the service. {@code priceCents} is what that group charges (catalog price when not overridden). */
    public record GroupUsage(UUID groupId, String groupName, int priceCents, boolean priceOverridden) {
    }

    static OwnerServiceResponse from(ServiceView s, List<GroupUsage> usedBy) {
        return new OwnerServiceResponse(s.id(), s.name(), s.slug(), s.description(), s.durationMinutes(),
                s.priceCents(), s.depositCents(), s.currency(), s.color(), s.schedulingMode(), s.active(), s.sortOrder(), s.photoUrls(), usedBy);
    }

    static GroupUsage usage(GroupServiceView row, String groupName, ServiceView service) {
        return new GroupUsage(row.groupId(), groupName, row.priceCents() != null ? row.priceCents() : service.priceCents(),
                row.priceCents() != null);
    }
}
