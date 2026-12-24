package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Decides whether a client belongs to a segment. Pure: "today" and the business time zone are passed in. */
public final class SegmentMatcher {

    private SegmentMatcher() {
    }

    public static boolean matches(SegmentFilter filter, ClientSnapshot client, LocalDate today, ZoneId zone) {
        if (!filter.serviceIds().isEmpty() && !servicesMatch(filter, client)) {
            return false;
        }
        if (filter.groupId() != null && !filter.groupId().equals(client.groupId())) {
            return false;
        }
        if (filter.marketingConsent() != null && filter.marketingConsent() != client.marketingConsent()) {
            return false;
        }
        if (filter.minVisits() != null && client.visits() < filter.minVisits()) {
            return false;
        }
        if (filter.maxVisits() != null && client.visits() > filter.maxVisits()) {
            return false;
        }
        if (filter.minPoints() != null && client.points() < filter.minPoints()) {
            return false;
        }
        if (filter.maxPoints() != null && client.points() > filter.maxPoints()) {
            return false;
        }
        return lastVisitMatches(filter, client.lastVisit(), today, zone);
    }

    private static boolean servicesMatch(SegmentFilter filter, ClientSnapshot client) {
        return filter.serviceMatch() == ServiceMatch.ALL
                ? client.servicesDone().containsAll(filter.serviceIds())
                : filter.serviceIds().stream().anyMatch(client.servicesDone()::contains);
    }

    private static boolean lastVisitMatches(SegmentFilter filter, Instant lastVisit, LocalDate today, ZoneId zone) {
        boolean filtersByLastVisit = filter.lastVisitBefore() != null || filter.lastVisitAfter() != null || filter.notSeenForMonths() != null;
        if (!filtersByLastVisit) {
            return true;
        }
        if (lastVisit == null) {
            return false;
        }
        LocalDate last = lastVisit.atZone(zone).toLocalDate();
        if (filter.lastVisitBefore() != null && !last.isBefore(filter.lastVisitBefore())) {
            return false;
        }
        if (filter.lastVisitAfter() != null && !last.isAfter(filter.lastVisitAfter())) {
            return false;
        }
        return filter.notSeenForMonths() == null || last.isBefore(today.minusMonths(filter.notSeenForMonths()));
    }
}
