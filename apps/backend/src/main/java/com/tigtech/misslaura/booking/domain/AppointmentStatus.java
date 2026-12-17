package com.tigtech.misslaura.booking.domain;

import java.util.List;

public enum AppointmentStatus {
    /** Booked online and waiting for the deposit. The time is held for a short while. */
    AWAITING_PAYMENT, CONFIRMED, CANCELLED, COMPLETED, NO_SHOW;

    /** Statuses that keep their time slot taken. */
    public static final List<AppointmentStatus> HOLDING_SLOT = List.of(AWAITING_PAYMENT, CONFIRMED);
}
