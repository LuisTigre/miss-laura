package com.tigtech.misslaura.shared.events;

/** A booking is now confirmed: booked directly, or its deposit arrived. */
public record AppointmentConfirmed(AppointmentSnapshot appointment) {
}
