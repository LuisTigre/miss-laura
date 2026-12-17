package com.tigtech.misslaura.booking.domain;

public enum EarnMode {
    /** A fixed number of points for every completed appointment. */
    PER_VISIT,
    /** A number of points for every whole currency unit (1 PLN) of the appointment total. */
    PER_AMOUNT
}
