package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * One line of the points ledger. Lines are only ever added; a mistake is undone by a {@link LoyaltyReason#REVERSED}
 * line whose {@code reversesId} names the line it undoes.
 */
public record LoyaltyEntry(
        long id,
        UUID clientId,
        int points,
        LoyaltyReason reason,
        UUID appointmentId,
        UUID rewardId,
        String note,
        Instant createdAt,
        String createdBy,
        Long reversesId
) {
}
