package com.tigtech.misslaura.scheduling.domain;

import java.util.UUID;

/** A person whose time can be booked. */
public record StaffView(UUID id, String name, boolean active) {
}
