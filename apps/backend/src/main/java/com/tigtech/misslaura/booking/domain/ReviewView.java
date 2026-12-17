package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.util.UUID;

/** A review as the owner sees it. The public list shows the same without {@code clientName} and the hidden flag. */
public record ReviewView(
        UUID id,
        UUID appointmentId,
        int rating,
        String comment,
        String authorName,
        String clientName,
        String serviceName,
        Instant appointmentStartAt,
        Instant createdAt,
        boolean hidden,
        String ownerReply,
        Instant ownerRepliedAt
) {
}
