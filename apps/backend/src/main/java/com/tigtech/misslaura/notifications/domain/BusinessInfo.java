package com.tigtech.misslaura.notifications.domain;

import java.time.ZoneId;

/** The business details that go into messages. {@code publicUrl} is where the booking site lives, without a trailing slash. */
public record BusinessInfo(String name, String phone, String instagram, ZoneId zone, String publicUrl, String ownerEmail) {
}
