package com.tigtech.misslaura.catalog.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.StaffChoice;
import com.tigtech.misslaura.catalog.domain.StaffRule;
import com.tigtech.misslaura.catalog.domain.DisplayStyle;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "client_group", uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id", "slug"}))
@Getter
@Setter
@NoArgsConstructor
public class ClientGroupEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 80)
    private String slug;

    @Column(nullable = false, length = 7)
    private String color = "#c2410c";

    @Column(columnDefinition = "text")
    private String description;

    @Column(nullable = false)
    private int priority;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** The one group whose time slots every other group follows. */
    @Column(name = "is_default", nullable = false)
    private boolean defaultGroup;

    @Column(name = "calendar_id", nullable = false)
    private UUID calendarId;

    @Embedded
    private RuleColumns rules = new RuleColumns();

    /** Hibernate leaves an embeddable null when all its columns are null; the rules are then simply all inherited. */
    public RuleColumns getRules() {
        if (rules == null) {
            rules = new RuleColumns();
        }
        return rules;
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "display_style", nullable = false, length = 16)
    private DisplayStyle displayStyle = DisplayStyle.LIST;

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

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public ClientGroupView toView() {
        return new ClientGroupView(id, name, slug, color, description, priority, active, sortOrder, calendarId,
                getRules().toRuleSet(), createdAt, defaultGroup, displayStyle);
    }
}
