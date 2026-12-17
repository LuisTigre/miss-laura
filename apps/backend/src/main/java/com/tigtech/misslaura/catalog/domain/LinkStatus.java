package com.tigtech.misslaura.catalog.domain;

/** Why a booking link can or cannot be used right now. The public side never tells which reason applies. */
public enum LinkStatus {
    ACTIVE, INACTIVE, REVOKED, EXPIRED, USED_UP
}
