package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.booking.domain.LoyaltyEntry;
import com.tigtech.misslaura.booking.domain.LoyaltyReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/**
 * One line of the append-only points ledger. Every column is insert-only and there is no setter: the database also
 * refuses updates and deletes, so a line can never change once written.
 */
@Entity
@Table(name = "loyalty_ledger")
@Getter
@NoArgsConstructor
public class LoyaltyLedgerEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    @Column(nullable = false, updatable = false)
    private int points;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private LoyaltyReason reason;

    @Column(name = "appointment_id", updatable = false)
    private UUID appointmentId;

    @Column(name = "reward_id", updatable = false)
    private UUID rewardId;

    @Column(updatable = false, length = 300)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "created_by", nullable = false, updatable = false, length = 200)
    private String createdBy;

    @Column(name = "reverses_id", updatable = false)
    private Long reversesId;

    public LoyaltyLedgerEntity(UUID clientId, int points, LoyaltyReason reason, UUID appointmentId, UUID rewardId, String note,
                               Instant createdAt, String createdBy, Long reversesId) {
        this.clientId = clientId;
        this.points = points;
        this.reason = reason;
        this.appointmentId = appointmentId;
        this.rewardId = rewardId;
        this.note = note;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.reversesId = reversesId;
    }

    public LoyaltyEntry toView() {
        return new LoyaltyEntry(id, clientId, points, reason, appointmentId, rewardId, note, createdAt, createdBy, reversesId);
    }
}
