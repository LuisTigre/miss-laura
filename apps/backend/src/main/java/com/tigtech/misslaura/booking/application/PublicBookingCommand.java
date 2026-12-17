package com.tigtech.misslaura.booking.application;

import java.time.Instant;
import java.util.UUID;

public record PublicBookingCommand(
        String linkSlug,
        UUID serviceId,
        Instant startAt,
        String fullName,
        String phone,
        String email,
        String notes,
        String website
) {
}
