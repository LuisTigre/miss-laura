package com.tigtech.misslaura.shared.events;

import java.time.Instant;

/** A confirmed appointment moved to a new time. */
public record AppointmentRescheduled(AppointmentSnapshot appointment, Instant previousStartAt) {
}
