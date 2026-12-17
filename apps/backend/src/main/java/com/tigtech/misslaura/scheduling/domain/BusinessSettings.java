package com.tigtech.misslaura.scheduling.domain;

import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;

import java.time.ZoneId;
import java.util.UUID;

/** The business details and the default booking rules that groups, links and clients can override. There is exactly one set. */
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
        String instagramHandle,
        boolean showPrices,
        ServiceSelection serviceSelection,
        UUID defaultServiceId,
        int timeOnlyDurationMinutes
) {

    public ZoneId zone() {
        return ZoneId.of(timeZone);
    }

    public RuleSet ruleSet() {
        return new RuleSet(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, bufferMinutes,
                serviceSelection, defaultServiceId, timeOnlyDurationMinutes, false, null, null,
                java.util.Set.of(com.tigtech.misslaura.catalog.domain.PaymentMode.ONLINE), null, null, null, null);
    }
}
