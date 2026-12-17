package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.RuleSet;

import java.util.Set;
import java.util.UUID;

/**
 * The editable fields of a booking link. {@code slug} is only the readable part: the server adds a random tail to
 * links it creates, so a shared link cannot be guessed. A blank slug is made from the name.
 */
public record LinkCommand(
        UUID groupId,
        String name,
        String slug,
        String description,
        boolean listed,
        boolean active,
        RuleSet rules,
        Set<UUID> serviceIds,
        String note
) {
}
