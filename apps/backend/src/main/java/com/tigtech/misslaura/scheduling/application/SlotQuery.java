package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.SchedulingMode;

import java.util.UUID;

/**
 * What is being booked and where. {@code linkId} is only needed for a personal link that adds start times.
 * {@code ignoreMinNotice} is for the owner, who may book at short notice. {@code serviceId} (null for a time-only
 * booking) limits the staff members to those who do it; {@code staffId}, when set, to that one staff member.
 */
public record SlotQuery(
        UUID calendarId,
        UUID groupId,
        UUID linkId,
        SchedulingMode mode,
        int durationMinutes,
        EffectiveBookingRules rules,
        boolean ignoreMinNotice,
        UUID excludedAppointmentId,
        UUID serviceId,
        UUID staffId
) {

    public SlotQuery(UUID calendarId, UUID groupId, UUID linkId, SchedulingMode mode, int durationMinutes, EffectiveBookingRules rules,
                     boolean ignoreMinNotice, UUID excludedAppointmentId) {
        this(calendarId, groupId, linkId, mode, durationMinutes, rules, ignoreMinNotice, excludedAppointmentId, null, null);
    }

    public SlotQuery withoutLink() {
        return new SlotQuery(calendarId, groupId, null, mode, durationMinutes, rules, ignoreMinNotice, excludedAppointmentId, serviceId, staffId);
    }

    public SlotQuery forStaff(UUID serviceId, UUID staffId) {
        return new SlotQuery(calendarId, groupId, linkId, mode, durationMinutes, rules, ignoreMinNotice, excludedAppointmentId, serviceId, staffId);
    }
}
