package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** What a segment needs to know about one client: her group, consent, visits, the services done at them and her points balance. */
public record ClientSnapshot(UUID clientId, UUID groupId, boolean marketingConsent, int visits, Instant lastVisit, Set<UUID> servicesDone,
                             long points) {

    public ClientSnapshot {
        servicesDone = servicesDone == null ? Set.of() : Set.copyOf(servicesDone);
    }

    public ClientSnapshot(UUID clientId, UUID groupId, boolean marketingConsent, int visits, Instant lastVisit, Set<UUID> servicesDone) {
        this(clientId, groupId, marketingConsent, visits, lastVisit, servicesDone, 0);
    }
}
