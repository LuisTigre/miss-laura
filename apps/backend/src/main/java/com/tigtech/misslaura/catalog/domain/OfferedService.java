package com.tigtech.misslaura.catalog.domain;

/** A service as one group offers it: the catalog data with the price and deposit that group charges. */
public record OfferedService(ServiceView service, int priceCents, int depositCents) {
}
