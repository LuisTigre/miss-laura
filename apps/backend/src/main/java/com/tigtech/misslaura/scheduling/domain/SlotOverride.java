package com.tigtech.misslaura.scheduling.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * A change to one date. {@code allGroups} overrides apply to every client group; an override made for one group
 * wins over an all-groups one. A closed date has no fixed slots and no open windows; otherwise {@code startTimes}
 * replace that day's fixed slots.
 */
public record SlotOverride(LocalDate date, boolean allGroups, boolean closed, List<java.time.LocalTime> startTimes) {

    public SlotOverride {
        startTimes = startTimes == null ? List.of() : List.copyOf(startTimes);
    }
}
