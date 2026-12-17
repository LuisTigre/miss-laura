package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.RuleSet;

import java.util.UUID;

/** The editable fields of a client group. A blank slug is made from the name; a null calendar means the default one. */
public record GroupCommand(
        String name,
        String slug,
        String color,
        String description,
        int priority,
        boolean active,
        UUID calendarId,
        RuleSet rules
) {
}
