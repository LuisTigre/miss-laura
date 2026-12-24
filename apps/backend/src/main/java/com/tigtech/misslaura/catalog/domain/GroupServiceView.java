package com.tigtech.misslaura.catalog.domain;

import java.util.UUID;

/** A service a group can book. A {@code null} price or deposit means "the catalog value". */
public record GroupServiceView(UUID groupId, UUID serviceId, Integer priceCents, Integer depositCents, int sortOrder) {
}
