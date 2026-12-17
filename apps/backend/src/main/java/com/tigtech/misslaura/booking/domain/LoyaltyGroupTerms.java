package com.tigtech.misslaura.booking.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What one client group changes about earning: it can opt out, earn faster or slower (a multiplier), or use its own mode
 * and rate. A null mode or rate inherits the business rule.
 */
public record LoyaltyGroupTerms(UUID groupId, boolean optedOut, BigDecimal multiplier, EarnMode earnMode, BigDecimal earnRate) {

    public static final LoyaltyGroupTerms NONE = new LoyaltyGroupTerms(null, false, BigDecimal.ONE, null, null);

    public LoyaltyGroupTerms {
        multiplier = multiplier == null ? BigDecimal.ONE : multiplier;
    }
}
