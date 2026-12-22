package com.tigtech.misslaura.scheduling.domain;

/**
 * How a business presents itself: brand images and colour, contact and place, and the currency of new services.
 * Any of the texts may be null, which keeps the app's own look.
 */
public record BusinessProfile(
        String logoUrl,
        String coverUrl,
        String brandColor,
        String whatsapp,
        String address,
        String defaultCurrency
) {

    public static final String DEFAULT_CURRENCY = "PLN";
}
