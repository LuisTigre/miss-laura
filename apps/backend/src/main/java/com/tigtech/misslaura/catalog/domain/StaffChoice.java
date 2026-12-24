package com.tigtech.misslaura.catalog.domain;

/** How a booking flow picks the staff member. */
public enum StaffChoice {
    /** The client picks one of the staff members who do the service, or "anyone". */
    CLIENT_CHOOSES,
    /** The client does not choose: the first free staff member takes it. */
    AUTOMATIC,
    /** Always the same staff member. */
    FIXED
}
