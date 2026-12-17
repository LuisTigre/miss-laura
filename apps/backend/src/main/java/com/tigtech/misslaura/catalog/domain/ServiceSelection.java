package com.tigtech.misslaura.catalog.domain;

/** Whether, and how, the client chooses a service when booking. */
public enum ServiceSelection {
    /** The public page lists the available services; the client picks one, then a time. */
    CLIENT_CHOOSES,
    /** The client does not see services; the booking uses the default service. */
    PRESET,
    /** The client only picks a time; no service is attached and the appointment uses a fixed length. */
    TIME_ONLY
}
