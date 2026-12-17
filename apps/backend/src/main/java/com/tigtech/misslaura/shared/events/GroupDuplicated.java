package com.tigtech.misslaura.shared.events;

import java.util.UUID;

/** A client group was duplicated; other modules copy what they keep per group (slots, windows). */
public record GroupDuplicated(UUID sourceGroupId, UUID newGroupId) {
}
