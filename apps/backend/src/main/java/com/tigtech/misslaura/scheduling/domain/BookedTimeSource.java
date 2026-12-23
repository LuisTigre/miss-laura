package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Port owned by scheduling: the module that stores appointments (booking, which sits above scheduling)
 * implements it so the availability engine can see the appointments that hold a time without depending on that module.
 */
public interface BookedTimeSource {

    /**
     * Appointments on one calendar that hold their time (confirmed or waiting for a deposit) and overlap [from, to),
     * leaving out {@code excludedAppointmentId} when it is not null. Appointments of other calendars never block.
     */
    List<BookedTime> holdingBetween(UUID calendarId, Instant from, Instant to, UUID excludedAppointmentId);
}
