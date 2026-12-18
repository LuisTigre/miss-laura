package com.tigtech.misslaura.scheduling.domain;

import java.util.UUID;

/** A Default slot as the owner saves it: the id of the slot it changes, or null for a new one. */
public record SlotEdit(UUID id, WeeklyRange range) {
}
