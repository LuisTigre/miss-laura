package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.booking.domain.SegmentFilter;
import com.tigtech.misslaura.booking.domain.ServiceMatch;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A saved filter of the Clients page. */
@Entity
@Table(name = "client_segment")
@Getter
@Setter
@NoArgsConstructor
public class SegmentEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "client_segment_service", joinColumns = @JoinColumn(name = "segment_id"))
    @Column(name = "service_id")
    private Set<UUID> serviceIds = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "service_match", nullable = false, length = 8)
    private ServiceMatch serviceMatch = ServiceMatch.ANY;

    @Column(name = "group_id")
    private UUID groupId;

    @Column(name = "last_visit_before")
    private LocalDate lastVisitBefore;

    @Column(name = "last_visit_after")
    private LocalDate lastVisitAfter;

    @Column(name = "not_seen_months")
    private Integer notSeenMonths;

    @Column(name = "min_visits")
    private Integer minVisits;

    @Column(name = "max_visits")
    private Integer maxVisits;

    @Column(name = "marketing_consent")
    private Boolean marketingConsent;

    @Column(name = "min_points")
    private Integer minPoints;

    @Column(name = "max_points")
    private Integer maxPoints;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public SegmentFilter filter() {
        return new SegmentFilter(serviceIds, serviceMatch, groupId, lastVisitBefore, lastVisitAfter, notSeenMonths, minVisits,
                maxVisits, marketingConsent, minPoints, maxPoints);
    }

    public void applyFilter(SegmentFilter filter) {
        serviceIds = new HashSet<>(filter.serviceIds());
        serviceMatch = filter.serviceMatch();
        groupId = filter.groupId();
        lastVisitBefore = filter.lastVisitBefore();
        lastVisitAfter = filter.lastVisitAfter();
        notSeenMonths = filter.notSeenForMonths();
        minVisits = filter.minVisits();
        maxVisits = filter.maxVisits();
        marketingConsent = filter.marketingConsent();
        minPoints = filter.minPoints();
        maxPoints = filter.maxPoints();
    }
}
