package com.tigtech.misslaura.catalog.domain;

import java.time.Instant;
import java.util.UUID;

/** A group of clients with its own link, color, slots and rules. Nothing in the code knows what a group is called. */
public record ClientGroupView(
        UUID id,
        String name,
        String slug,
        String color,
        String description,
        int priority,
        boolean active,
        int sortOrder,
        UUID calendarId,
        RuleSet rules,
        Instant createdAt,
        /** The group that holds the owner's time slots; every other group follows them with its own restrictions. */
        boolean defaultGroup,
        /** How its booking page shows the services. */
        DisplayStyle displayStyle
) {

    public ClientGroupView {
        displayStyle = displayStyle == null ? DisplayStyle.LIST : displayStyle;
    }

    public ClientGroupView(UUID id, String name, String slug, String color, String description, int priority, boolean active,
                           int sortOrder, UUID calendarId, RuleSet rules, Instant createdAt, boolean defaultGroup) {
        this(id, name, slug, color, description, priority, active, sortOrder, calendarId, rules, createdAt, defaultGroup, DisplayStyle.LIST);
    }
}
