package com.tigtech.misslaura.shared.events;

import java.util.UUID;

/** A new business was created; each module sets up its defaults for it. Published inside that business. */
public record TenantCreated(UUID tenantId, String name) {
}
