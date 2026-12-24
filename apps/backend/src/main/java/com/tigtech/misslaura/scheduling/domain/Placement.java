package com.tigtech.misslaura.scheduling.domain;

import java.util.UUID;

/** Where a booking goes: the staff member who takes it, or null when the business has no staff members. */
public record Placement(UUID staffId) {

    public static final Placement NO_STAFF = new Placement(null);
}
