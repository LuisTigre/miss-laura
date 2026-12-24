package com.tigtech.misslaura.catalog.domain;

import java.time.Instant;

/**
 * The access state of a booking link. A link is usable only if it is active, not revoked, not expired and under
 * its booking limit. Every public call of a link must check this on the server.
 */
public record LinkAccess(boolean active, Instant expiresAt, Instant revokedAt, Integer maxBookings, int bookingsCount) {

    public LinkStatus status(Instant now) {
        if (revokedAt != null) {
            return LinkStatus.REVOKED;
        }
        if (!active) {
            return LinkStatus.INACTIVE;
        }
        if (expiresAt != null && !now.isBefore(expiresAt)) {
            return LinkStatus.EXPIRED;
        }
        if (maxBookings != null && bookingsCount >= maxBookings) {
            return LinkStatus.USED_UP;
        }
        return LinkStatus.ACTIVE;
    }

    public boolean isUsable(Instant now) {
        return status(now) == LinkStatus.ACTIVE;
    }
}
