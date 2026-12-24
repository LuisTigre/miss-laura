package com.tigtech.misslaura.catalog.domain;

/** How a client pays. */
public enum PaymentMode {
    /** Through the connected card payment provider. */
    ONLINE,
    /** Cash or bank transfer: the owner marks the booking as paid by hand. */
    MANUAL
}
