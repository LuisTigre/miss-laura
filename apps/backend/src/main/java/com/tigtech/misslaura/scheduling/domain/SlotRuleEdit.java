package com.tigtech.misslaura.scheduling.domain;

import java.time.LocalTime;
import java.util.UUID;

/** A group's choice for one Default slot: off, or on with the range it offers (null times mean the whole slot). */
public record SlotRuleEdit(UUID slotId, boolean enabled, LocalTime start, LocalTime end) {
}
