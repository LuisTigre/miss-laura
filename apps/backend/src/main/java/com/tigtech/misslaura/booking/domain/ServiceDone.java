package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * A service recorded as done on an appointment. Name and duration are copied when it is attached, like the booking's own
 * service name, so history does not change when the catalog does. The price is copied too and the owner may edit it.
 */
public record ServiceDone(UUID id, UUID serviceId, String serviceName, int priceCents, int durationMinutes, Instant createdAt) {
}
