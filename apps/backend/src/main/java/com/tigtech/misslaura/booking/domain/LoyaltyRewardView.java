package com.tigtech.misslaura.booking.domain;

import java.util.UUID;

/**
 * A reward the owner defines. {@code value} is the amount in cents for {@link RewardType#DISCOUNT_AMOUNT} and the
 * percentage (1 to 100) for {@link RewardType#DISCOUNT_PERCENT}; a free service uses {@code serviceId} instead.
 */
public record LoyaltyRewardView(UUID id, String name, int pointsCost, RewardType type, UUID serviceId, Integer value, boolean active,
                                int sortOrder) {
}
