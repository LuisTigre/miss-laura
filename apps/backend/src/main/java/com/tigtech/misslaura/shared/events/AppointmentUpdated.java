package com.tigtech.misslaura.shared.events;

/** A confirmed appointment kept its start but changed in place, for example when its length changed. */
public record AppointmentUpdated(AppointmentSnapshot appointment) {
}
