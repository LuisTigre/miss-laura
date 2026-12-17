package com.tigtech.misslaura.scheduling.domain;

import java.time.ZoneId;

/** The business details and booking rules. There is exactly one set. */
public record BusinessSettings(
        String businessName,
        String timeZone,
        int slotIntervalMinutes,
        int minNoticeMinutes,
        int maxAdvanceDays,
        int bufferMinutes,
        int cancellationNoticeHours,
        String bookingIntro,
        String contactPhone,
        String instagramHandle
) {

    public ZoneId zone() {
        return ZoneId.of(timeZone);
    }

    public AvailabilityRules availabilityRules() {
        return new AvailabilityRules(zone(), slotIntervalMinutes, bufferMinutes, minNoticeMinutes, maxAdvanceDays);
    }
}
