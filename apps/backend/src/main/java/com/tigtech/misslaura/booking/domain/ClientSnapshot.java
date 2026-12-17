package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** What a segment needs to know about one client: her group, consent, visits and the services done at them. */
public record ClientSnapshot(UUID clientId, UUID groupId, boolean marketingConsent, int visits, Instant lastVisit, Set<UUID> servicesDone) {

    public ClientSnapshot {
        servicesDone = servicesDone == null ? Set.of() : Set.copyOf(servicesDone);
    }
}
