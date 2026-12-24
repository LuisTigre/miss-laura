package com.tigtech.misslaura.catalog.domain;

import java.util.UUID;

/**
 * A flow's staff setting. On a link, a null {@code choice} means it follows its group; on a group, a null choice means
 * automatic. {@code staffId} is the staff member of a FIXED flow.
 */
public record StaffRule(StaffChoice choice, UUID staffId) {

    public static final StaffRule INHERIT = new StaffRule(null, null);
    public static final StaffRule AUTOMATIC = new StaffRule(StaffChoice.AUTOMATIC, null);

    public StaffRule {
        if (choice != StaffChoice.FIXED) {
            staffId = null;
        }
    }

    /** The link's own setting when it has one, else the group's, else automatic. */
    public static StaffRule resolve(StaffRule group, StaffRule link) {
        if (link != null && link.choice() != null) {
            return link;
        }
        if (group != null && group.choice() != null) {
            return group;
        }
        return AUTOMATIC;
    }
}
