package com.tigtech.misslaura.catalog.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.catalog.domain.SchedulingMode;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.UUID;

@Entity
@Table(name = "service", uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id", "slug"}))
@Getter
@Setter
@NoArgsConstructor
public class ServiceEntity {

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

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "price_cents", nullable = false)
    private int priceCents;

    @Column(name = "deposit_cents", nullable = false)
    private int depositCents;

    @Column(nullable = false, length = 3)
    private String currency = "PLN";

    @Column(nullable = false, length = 7)
    private String color = "#c2410c";

    @Enumerated(EnumType.STRING)
    @Column(name = "scheduling_mode", nullable = false, length = 16)
    private SchedulingMode schedulingMode = SchedulingMode.FIXED_SLOTS;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "photo_urls", nullable = false)
    private String[] photoUrls = {};

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public ServiceView toView() {
        return new ServiceView(id, name, slug, description, durationMinutes, priceCents, depositCents, currency, color, schedulingMode, active, sortOrder,
                photoUrls == null ? java.util.List.of() : java.util.List.of(photoUrls));
    }
}
