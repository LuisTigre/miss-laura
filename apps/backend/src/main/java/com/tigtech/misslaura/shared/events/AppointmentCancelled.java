package com.tigtech.misslaura.shared.events;

/** An appointment was cancelled, by the client from their link or by the owner. */
public record AppointmentCancelled(AppointmentSnapshot appointment, boolean byClient) {
}
