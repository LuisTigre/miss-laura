package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.booking.domain.EarnMode;
import com.tigtech.misslaura.booking.domain.LoyaltySettings;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The one row of business-wide loyalty rules. */
@Entity
@Table(name = "loyalty_settings", uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id"}))
@Getter
@Setter
@NoArgsConstructor
public class LoyaltySettingsEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private boolean singleton = true;

    @Column(nullable = false)
    private boolean enabled;

    @Enumerated(EnumType.STRING)
    @Column(name = "earn_mode", nullable = false, length = 16)
    private EarnMode earnMode = EarnMode.PER_VISIT;

    @Column(name = "earn_rate", nullable = false, precision = 8, scale = 2)
    private BigDecimal earnRate = BigDecimal.ZERO;

    @Column(name = "points_expire_after_months")
    private Integer expireAfterMonths;

    @Column(name = "welcome_points", nullable = false)
    private int welcomePoints;

    @Column(name = "birthday_points")
    private Integer birthdayPoints;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public LoyaltySettings toView() {
        return new LoyaltySettings(enabled, earnMode, earnRate, expireAfterMonths, welcomePoints, birthdayPoints);
    }

    public void apply(LoyaltySettings s) {
        enabled = s.enabled();
        earnMode = s.earnMode();
        earnRate = s.earnRate();
        expireAfterMonths = s.expireAfterMonths();
        welcomePoints = s.welcomePoints();
        birthdayPoints = s.birthdayPoints();
    }
}
