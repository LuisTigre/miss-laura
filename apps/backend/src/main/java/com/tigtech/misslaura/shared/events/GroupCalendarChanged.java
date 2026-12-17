package com.tigtech.misslaura.shared.events;

import java.util.UUID;

/**
 * A client group is being moved to another calendar. Published before the change is saved: the module that stores
 * appointments moves the group's future appointments along, or refuses the move (409) when that would double-book.
 */
public record GroupCalendarChanged(UUID groupId, UUID fromCalendarId, UUID toCalendarId) {
}
