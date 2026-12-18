package com.tigtech.misslaura.scheduling.domain;

import java.time.LocalTime;
import java.util.UUID;

/**
 * One Default slot as a group sees it: the Default range, whether the group offers it, and the part it offers (the
 * whole slot, or a shorter range inside it).
 */
public record DefaultSlot(UUID slotId, WeeklyRange base, boolean enabled, LocalTime start, LocalTime end) {

    /** What the group offers of this slot, if anything. */
    public java.util.Optional<WeeklyRange> offered() {
        return enabled ? java.util.Optional.of(new WeeklyRange(base.day(), start, end)) : java.util.Optional.empty();
    }
}
