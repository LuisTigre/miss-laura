package com.tigtech.misslaura.scheduling.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Port owned by scheduling: the module that stores appointments (booking, which sits above scheduling)
 * implements it so the availability engine can see the confirmed ones without depending on that module.
 */
public interface BookedTimeSource {

    /** Appointments of {@code staffId} that overlap [from, to), leaving out {@code excludedAppointmentId} when it is not null. */
    List<TimeRange> confirmedBetween(UUID staffId, Instant from, Instant to, UUID excludedAppointmentId);
}
