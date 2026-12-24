package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.domain.SegmentFilter;
import com.tigtech.misslaura.booking.domain.ServiceMatch;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/** The filters of the Clients page as the API sends and receives them. A null field does not filter. */
public record SegmentFilterBody(
        @Schema(description = "Services done") Set<UUID> serviceIds,
        @Schema(description = "ANY: at least one of the services; ALL: every one of them") ServiceMatch serviceMatch,
        UUID groupId,
        @Schema(description = "Last visit before this date (business time zone)") LocalDate lastVisitBefore,
        @Schema(description = "Last visit after this date (business time zone)") LocalDate lastVisitAfter,
        @Schema(description = "Last visit more than this many months ago; relative to today, so a saved segment stays current")
        Integer notSeenForMonths,
        Integer minVisits,
        Integer maxVisits,
        @Schema(description = "true: only clients who agreed to hear from her; false: only those who did not") Boolean marketingConsent,
        @Schema(description = "Loyalty points balance of at least this") Integer minPoints,
        @Schema(description = "Loyalty points balance of at most this") Integer maxPoints
) {

    public SegmentFilterBody(Set<UUID> serviceIds, ServiceMatch serviceMatch, UUID groupId, LocalDate lastVisitBefore,
                             LocalDate lastVisitAfter, Integer notSeenForMonths, Integer minVisits, Integer maxVisits, Boolean marketingConsent) {
        this(serviceIds, serviceMatch, groupId, lastVisitBefore, lastVisitAfter, notSeenForMonths, minVisits, maxVisits,
                marketingConsent, null, null);
    }

    SegmentFilter toFilter() {
        return new SegmentFilter(serviceIds, serviceMatch, groupId, lastVisitBefore, lastVisitAfter, notSeenForMonths, minVisits,
                maxVisits, marketingConsent, minPoints, maxPoints);
    }

    static SegmentFilterBody of(SegmentFilter f) {
        return new SegmentFilterBody(f.serviceIds(), f.serviceMatch(), f.groupId(), f.lastVisitBefore(), f.lastVisitAfter(),
                f.notSeenForMonths(), f.minVisits(), f.maxVisits(), f.marketingConsent(), f.minPoints(), f.maxPoints());
    }
}
