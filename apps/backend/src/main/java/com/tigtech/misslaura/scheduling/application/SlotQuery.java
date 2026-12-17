package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.SchedulingMode;

import java.util.UUID;

/**
 * What is being booked and where. {@code linkId} is only needed for a personal link that adds start times.
 * {@code ignoreMinNotice} is for the owner, who may book at short notice.
 */
public record SlotQuery(
        UUID calendarId,
        UUID groupId,
        UUID linkId,
        SchedulingMode mode,
        int durationMinutes,
        EffectiveBookingRules rules,
        boolean ignoreMinNotice,
        UUID excludedAppointmentId
) {

    public SlotQuery withoutLink() {
        return new SlotQuery(calendarId, groupId, null, mode, durationMinutes, rules, ignoreMinNotice, excludedAppointmentId);
    }
}
