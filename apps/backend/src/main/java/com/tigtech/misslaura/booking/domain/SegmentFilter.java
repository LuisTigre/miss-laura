package com.tigtech.misslaura.booking.domain;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * The filters of the Clients page, which a saved segment stores as they are. A null (or empty) field does not filter.
 * Visits are bookings that took place: not cancelled, not a no-show, and already started.
 *
 * @param serviceIds       services done (see {@code serviceMatch})
 * @param groupId          the client's group
 * @param lastVisitBefore  last visit on a date before this one (a client who never visited has no last visit and is left out)
 * @param lastVisitAfter   last visit on a date after this one
 * @param notSeenForMonths last visit more than this many months ago; relative to today, so a saved segment stays current
 * @param minVisits        at least this many visits
 * @param maxVisits        at most this many visits
 * @param marketingConsent true: only clients who agreed to hear from her; false: only those who did not; null: either
 * @param minPoints        loyalty points balance of at least this
 * @param maxPoints        loyalty points balance of at most this
 */
public record SegmentFilter(
        Set<UUID> serviceIds,
        ServiceMatch serviceMatch,
        UUID groupId,
        LocalDate lastVisitBefore,
        LocalDate lastVisitAfter,
        Integer notSeenForMonths,
        Integer minVisits,
        Integer maxVisits,
        Boolean marketingConsent,
        Integer minPoints,
        Integer maxPoints
) {

    public static final SegmentFilter NONE = new SegmentFilter(Set.of(), ServiceMatch.ANY, null, null, null, null, null, null, null);

    public SegmentFilter(Set<UUID> serviceIds, ServiceMatch serviceMatch, UUID groupId, LocalDate lastVisitBefore,
                         LocalDate lastVisitAfter, Integer notSeenForMonths, Integer minVisits, Integer maxVisits, Boolean marketingConsent) {
        this(serviceIds, serviceMatch, groupId, lastVisitBefore, lastVisitAfter, notSeenForMonths, minVisits, maxVisits,
                marketingConsent, null, null);
    }

    public SegmentFilter {
        serviceIds = serviceIds == null ? Set.of() : Set.copyOf(serviceIds);
        serviceMatch = serviceMatch == null ? ServiceMatch.ANY : serviceMatch;
    }

    /** The same filter narrowed to clients who agreed to hear from her: what a campaign export uses. */
    public SegmentFilter withConsent() {
        return new SegmentFilter(serviceIds, serviceMatch, groupId, lastVisitBefore, lastVisitAfter, notSeenForMonths, minVisits,
                maxVisits, true, minPoints, maxPoints);
    }
}
