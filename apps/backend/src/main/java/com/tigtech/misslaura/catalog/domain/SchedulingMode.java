package com.tigtech.misslaura.catalog.domain;

/** How a service picks its start times. */
public enum SchedulingMode {
    /** Starts only at the fixed slot times of the client group (for example 10:00 and 16:30). */
    FIXED_SLOTS,
    /** Starts at any grid time inside the group's open windows, as long as it fits in a free gap. */
    FLEXIBLE
}
