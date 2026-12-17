package com.tigtech.misslaura.catalog.application;

import java.util.UUID;

/** One service in a group's list, with optional price and deposit overrides (null = the catalog value). */
public record GroupServiceCommand(UUID serviceId, Integer priceCents, Integer depositCents) {
}
