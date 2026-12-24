package com.tigtech.misslaura.scheduling.domain;

import java.util.Optional;
import java.util.UUID;

/** One Default slot as a group sees it: the Default range, and whether the group offers it. */
public record DefaultSlot(UUID slotId, WeeklyRange range, boolean enabled) {

    /** The slot, if the group offers it. */
    public Optional<WeeklyRange> offered() {
        return enabled ? Optional.of(range) : Optional.empty();
    }
}
