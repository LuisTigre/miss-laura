package com.tigtech.misslaura.booking.domain;

public enum RewardType {
    /** Takes a fixed amount (in cents) off the appointment total. */
    DISCOUNT_AMOUNT,
    /** Takes a percentage off the appointment total. */
    DISCOUNT_PERCENT,
    /** Makes one service free: its price on the appointment is taken off. */
    FREE_SERVICE
}
