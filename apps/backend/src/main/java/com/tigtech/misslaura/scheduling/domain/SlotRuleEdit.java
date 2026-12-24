package com.tigtech.misslaura.scheduling.domain;

import java.util.UUID;

/** A group's choice for one Default slot: offered or not. */
public record SlotRuleEdit(UUID slotId, boolean enabled) {
}
