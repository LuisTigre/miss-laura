package com.tigtech.misslaura.notifications.domain;

import java.time.ZoneId;

/**
 * The business details that go into messages. {@code publicUrl} is where the booking site lives, without a trailing slash.
 * {@code logoUrl}, {@code brandColor} (#rrggbb) and {@code address} may be null: messages then keep the app's own look.
 */
public record BusinessInfo(String name, String phone, String instagram, ZoneId zone, String publicUrl, String ownerEmail,
                           String logoUrl, String brandColor, String address) {

    public BusinessInfo(String name, String phone, String instagram, ZoneId zone, String publicUrl, String ownerEmail) {
        this(name, phone, instagram, zone, publicUrl, ownerEmail, null, null, null);
    }
}
