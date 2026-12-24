package com.tigtech.misslaura.shared.events;

import java.util.UUID;

/** A business saved its profile; {@code logoUrl} is its logo now, or null for none. */
public record BusinessBrandChanged(UUID tenantId, String logoUrl) {
}
