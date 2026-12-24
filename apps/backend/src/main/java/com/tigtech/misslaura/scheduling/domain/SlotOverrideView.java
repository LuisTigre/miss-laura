package com.tigtech.misslaura.scheduling.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** A stored date override. {@code groupId} null means it applies to every group. */
public record SlotOverrideView(UUID id, LocalDate date, UUID groupId, boolean closed, List<LocalTime> startTimes) {
}
