package com.tigtech.misslaura.booking.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** When may a client cancel on their own? Until {@code noticeHours} before the start, and only while confirmed. A booking still waiting for its deposit can always be dropped. */
public final class CancellationPolicy {

    private CancellationPolicy() {
    }

    /** The reason a client cannot cancel (safe to show), or empty when they can. */
    public static Optional<String> blockedReason(AppointmentStatus status, Instant start, Instant now, int noticeHours) {
        if (status == AppointmentStatus.CANCELLED) {
            return Optional.of("This booking is already cancelled.");
        }
        if (status == AppointmentStatus.AWAITING_PAYMENT) {
            return Optional.empty();
        }
        if (status != AppointmentStatus.CONFIRMED) {
            return Optional.of("This booking can no longer be cancelled.");
        }
        if (!now.isBefore(start)) {
            return Optional.of("This appointment has already started.");
        }
        Instant lastMoment = start.minus(Duration.ofHours(noticeHours));
        if (now.isAfter(lastMoment)) {
            return Optional.of("Bookings can only be cancelled online up to " + noticeHours
                    + " hours before the start. Please contact us directly.");
        }
        return Optional.empty();
    }
}
