package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.booking.domain.EarnMode;
import com.tigtech.misslaura.booking.domain.LoyaltyGroupTerms;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/** What one client group changes about earning points. */
@Entity
@Table(name = "loyalty_group_setting")
@Getter
@Setter
@NoArgsConstructor
public class LoyaltyGroupSettingEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @Column(name = "group_id")
    private UUID groupId;

    @Column(name = "opted_out", nullable = false)
    private boolean optedOut;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal multiplier = BigDecimal.ONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "earn_mode", length = 16)
    private EarnMode earnMode;

    @Column(name = "earn_rate", precision = 8, scale = 2)
    private BigDecimal earnRate;

    public LoyaltyGroupSettingEntity(UUID groupId) {
        this.groupId = groupId;
    }

    public LoyaltyGroupTerms toView() {
        return new LoyaltyGroupTerms(groupId, optedOut, multiplier, earnMode, earnRate);
    }

    public void apply(LoyaltyGroupTerms t) {
        optedOut = t.optedOut();
        multiplier = t.multiplier();
        earnMode = t.earnMode();
        earnRate = t.earnRate();
    }
}
