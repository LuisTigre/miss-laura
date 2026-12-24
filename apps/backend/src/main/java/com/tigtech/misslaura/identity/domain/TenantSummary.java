package com.tigtech.misslaura.identity.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A business as the platform admin sees it: who runs it and who is still invited. */
public record TenantSummary(UUID id, String slug, String name, boolean active, boolean legacy, String logoUrl, Instant createdAt,
                            List<String> owners, List<PendingInvite> invites) {

    public record PendingInvite(UUID id, String email, Instant expiresAt) {
    }
}
