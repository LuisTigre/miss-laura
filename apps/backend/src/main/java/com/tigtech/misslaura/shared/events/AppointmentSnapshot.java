package com.tigtech.misslaura.shared.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Everything other modules need to know about an appointment when something happens to it. Events carry a copy,
 * so listeners never have to reach back into the booking module.
 */
public record AppointmentSnapshot(
        UUID appointmentId,
        String serviceName,
        Instant startAt,
        Instant endAt,
        int priceCents,
        int depositCents,
        int paidCents,
        String currency,
        String clientName,
        String clientPhone,
        String clientEmail,
        String clientNotes,
        String cancelToken,
        boolean bookedByOwner
) {
}
