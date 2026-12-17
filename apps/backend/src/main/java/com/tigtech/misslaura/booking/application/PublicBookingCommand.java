package com.tigtech.misslaura.booking.application;

import java.time.Instant;

public record PublicBookingCommand(
        String serviceSlug,
        Instant startAt,
        String fullName,
        String phone,
        String email,
        String notes,
        String website
) {
}
