package com.tigtech.misslaura.booking.domain;

/** Where a client's marketing consent was given, kept as a record of how it was obtained. */
public enum ConsentSource {
    /** The unticked checkbox on the booking form. */
    BOOKING_FORM,
    /** The client said yes in person and the owner recorded it. */
    IN_PERSON
}
