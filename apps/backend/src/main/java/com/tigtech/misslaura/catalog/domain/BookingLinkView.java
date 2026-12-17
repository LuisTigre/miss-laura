package com.tigtech.misslaura.catalog.domain;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** What she shares. {@code serviceIds} empty means "every service of the group". */
public record BookingLinkView(
        UUID id,
        UUID groupId,
        String name,
        String slug,
        String slugSuffix,
        String description,
        boolean listed,
        boolean active,
        int sortOrder,
        RuleSet rules,
        Set<UUID> serviceIds,
        Instant expiresAt,
        Integer maxBookings,
        int bookingsCount,
        Instant revokedAt,
        UUID clientId,
        UUID replacedByLinkId,
        String note,
        Instant createdAt
) {

    public LinkAccess access() {
        return new LinkAccess(active, expiresAt, revokedAt, maxBookings, bookingsCount);
    }

    public boolean isPersonal() {
        return clientId != null;
    }
}
