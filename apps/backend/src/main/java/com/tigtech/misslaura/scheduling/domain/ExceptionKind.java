package com.tigtech.misslaura.scheduling.domain;

/** What a date-specific exception does to the weekly base schedule of that date. */
public enum ExceptionKind {
    /** No working hours at all on that date. */
    DAY_OFF,
    /** The weekly hours of that date are replaced by the given range(s). */
    CUSTOM_HOURS,
    /** A range worked on top of the weekly hours. */
    EXTRA_SHIFT
}
