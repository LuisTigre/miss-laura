package com.tigtech.misslaura.booking.domain;

import java.util.UUID;

/** A loyalty reward used on an appointment: which one, how many points it cost and what it took off the total. */
public record LoyaltyUse(UUID rewardId, String rewardName, int pointsSpent, int discountCents) {
}
