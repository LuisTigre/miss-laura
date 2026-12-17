package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.LoyaltyRewardView;
import com.tigtech.misslaura.booking.domain.RewardType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** A reward in the catalog. Never deleted: the ledger refers to it. */
@Entity
@Table(name = "loyalty_reward")
@Getter
@Setter
@NoArgsConstructor
public class LoyaltyRewardEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "points_cost", nullable = false)
    private int pointsCost;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RewardType type;

    @Column(name = "service_id")
    private UUID serviceId;

    @Column(name = "reward_value")
    private Integer value;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public LoyaltyRewardView toView() {
        return new LoyaltyRewardView(id, name, pointsCost, type, serviceId, value, active, sortOrder);
    }
}
