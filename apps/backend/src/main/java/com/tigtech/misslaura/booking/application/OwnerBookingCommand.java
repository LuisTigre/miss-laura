package com.tigtech.misslaura.booking.application;

import java.time.Instant;
import java.util.UUID;

/**
 * The owner books for a client. Give {@code clientId} for an existing client, or a name (and optionally phone and
 * email) for a new or matching one. {@code priceCents} overrides the service price when set.
 */
public record OwnerBookingCommand(
        UUID serviceId,
        Instant startAt,
        UUID clientId,
        String fullName,
        String phone,
        String email,
        String notes,
        String ownerNotes,
        Integer priceCents
) {
}
