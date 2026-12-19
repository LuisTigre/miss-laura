package com.tigtech.misslaura.identity.domain;

import java.util.UUID;

/** A business on the platform. {@code legacy} is the first one (Miss Laura): it keeps the old /book addresses. */
public record TenantView(UUID id, String slug, String name, boolean active, boolean legacy) {
}
