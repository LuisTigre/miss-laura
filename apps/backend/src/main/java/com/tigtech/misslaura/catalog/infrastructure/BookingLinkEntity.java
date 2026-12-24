package com.tigtech.misslaura.catalog.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.StaffChoice;
import com.tigtech.misslaura.catalog.domain.StaffRule;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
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
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "booking_link")
@Getter
@Setter
@NoArgsConstructor
public class BookingLinkEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 120)
    private String slug;

    @Column(name = "slug_suffix", length = 12)
    private String slugSuffix;

    @Column(columnDefinition = "text")
    private String description;

    @Column(nullable = false)
    private boolean listed;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Embedded
    private RuleColumns rules = new RuleColumns();

    /** Hibernate leaves an embeddable null when all its columns are null; the rules are then simply all inherited. */
    public RuleColumns getRules() {
        if (rules == null) {
            rules = new RuleColumns();
        }
        return rules;
    }

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "booking_link_service", joinColumns = @JoinColumn(name = "link_id"))
    @Column(name = "service_id")
    private Set<UUID> serviceIds = new HashSet<>();

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "max_bookings")
    private Integer maxBookings;

    @Column(name = "bookings_count", nullable = false)
    private int bookingsCount;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "client_id")
    private UUID clientId;

    @Column(name = "replaced_by_link_id")
    private UUID replacedByLinkId;

    @Column(columnDefinition = "text")
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** How this flow picks the staff member; null follows the level above. */
    @Enumerated(EnumType.STRING)
    @Column(name = "staff_choice", length = 16)
    private StaffChoice staffChoice;

    @Column(name = "staff_id")
    private UUID staffId;

    public StaffRule staffRule() {
        return new StaffRule(staffChoice, staffId);
    }

    public void applyStaffRule(StaffRule rule) {
        this.staffChoice = rule.choice();
        this.staffId = rule.staffId();
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public BookingLinkView toView() {
        return new BookingLinkView(id, groupId, name, slug, slugSuffix, description, listed, active, sortOrder,
                getRules().toRuleSet(), Set.copyOf(serviceIds), expiresAt, maxBookings, bookingsCount, revokedAt, clientId,
                replacedByLinkId, note, createdAt);
    }
}
