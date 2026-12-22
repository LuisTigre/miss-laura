package com.tigtech.misslaura.identity.domain;

import java.util.UUID;

/**
 * A business on the platform. {@code legacy} is the first one (Miss Laura): it keeps the old /book addresses.
 * {@code logoUrl} is a copy of the logo from its profile, or null.
 */
public record TenantView(UUID id, String slug, String name, boolean active, boolean legacy, String logoUrl) {
}
