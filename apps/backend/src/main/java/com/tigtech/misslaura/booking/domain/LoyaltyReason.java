package com.tigtech.misslaura.booking.domain;

/** Why a line was added to the points ledger. */
public enum LoyaltyReason {
    /** Points for a completed appointment. */
    EARNED,
    /** One-off points on a client's first completed visit. */
    WELCOME,
    /** Points on the client's birthday. */
    BIRTHDAY,
    /** Points spent on a reward. */
    REDEEMED,
    /** Points that reached the end of their life. */
    EXPIRED,
    /** The owner added or took away points by hand. */
    MANUAL_ADJUSTMENT,
    /** Undoes an earlier line: an un-completed appointment, or an undone reward. */
    REVERSED
}
