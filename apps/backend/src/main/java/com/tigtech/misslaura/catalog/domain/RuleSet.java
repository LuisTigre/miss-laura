package com.tigtech.misslaura.catalog.domain;

import java.util.UUID;

/**
 * Booking rules at one level of the chain business, group, link, client. A {@code null} field means
 * "inherit from the level above". The business level is the only one that must be complete.
 */
public record RuleSet(
        Boolean showPrices,
        Integer minNoticeMinutes,
        Integer maxAdvanceDays,
        Integer cancellationNoticeHours,
        Integer bufferMinutes,
        ServiceSelection serviceSelection,
        UUID defaultServiceId,
        Integer timeOnlyDurationMinutes
) {

    /** A level that overrides nothing. */
    public static final RuleSet EMPTY = new RuleSet(null, null, null, null, null, null, null, null);
}
