package com.tigtech.misslaura.booking.domain;

import java.math.BigDecimal;

/**
 * The business-wide rules of the points program. Off by default.
 *
 * @param earnRate              points per visit, or points per 1 PLN of the total, depending on the mode
 * @param expireAfterMonths     points older than this many months expire; null means they never do
 * @param welcomePoints         extra points on a client's first completed visit
 * @param birthdayPoints        points on a client's birthday; null or 0 means none
 */
public record LoyaltySettings(
        boolean enabled,
        EarnMode earnMode,
        BigDecimal earnRate,
        Integer expireAfterMonths,
        int welcomePoints,
        Integer birthdayPoints
) {

    public static final LoyaltySettings OFF = new LoyaltySettings(false, EarnMode.PER_VISIT, BigDecimal.ZERO, null, 0, null);

    public LoyaltySettings {
        earnMode = earnMode == null ? EarnMode.PER_VISIT : earnMode;
        earnRate = earnRate == null ? BigDecimal.ZERO : earnRate;
    }
}
