package com.tigtech.misslaura.shared.events;

import java.time.Instant;
import java.util.UUID;

/** Someone was invited to run a business; the notifications module emails them the link. */
public record OwnerInvited(UUID tenantId, String businessName, String email, String acceptUrl, Instant expiresAt) {
}
