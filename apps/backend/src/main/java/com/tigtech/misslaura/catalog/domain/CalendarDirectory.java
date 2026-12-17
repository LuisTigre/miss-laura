package com.tigtech.misslaura.catalog.domain;

import java.util.UUID;

/** Owned by catalog: scheduling, which sits above it, implements this so a group can point at a calendar. */
public interface CalendarDirectory {

    boolean exists(UUID calendarId);

    /** The calendar a new group is put on when none is chosen: the first active one. */
    UUID defaultCalendarId();
}
