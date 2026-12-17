package com.tigtech.misslaura.scheduling.domain;

import java.time.ZoneId;

/** The booking rules from the business settings that shape the free slots. */
public record AvailabilityRules(
        ZoneId zone,
        int slotIntervalMinutes,
        int bufferMinutes,
        int minNoticeMinutes,
        int maxAdvanceDays
) {

    public AvailabilityRules {
        if (slotIntervalMinutes <= 0) {
            throw new IllegalArgumentException("slotIntervalMinutes must be positive");
        }
        if (bufferMinutes < 0 || minNoticeMinutes < 0 || maxAdvanceDays < 0) {
            throw new IllegalArgumentException("buffer, notice and advance cannot be negative");
        }
    }

    /** The same rules, for an owner who may book at short notice. */
    public AvailabilityRules withoutMinNotice() {
        return new AvailabilityRules(zone, slotIntervalMinutes, bufferMinutes, 0, maxAdvanceDays);
    }
}
