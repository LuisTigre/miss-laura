package com.tigtech.misslaura.scheduling.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.scheduling.domain.SlotOverrideView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.UUID;

@Entity
@Table(name = "slot_override")
@Getter
@Setter
@NoArgsConstructor
public class SlotOverrideEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "override_date", nullable = false)
    private LocalDate date;

    /** Null: the override applies to every group. */
    @Column(name = "group_id")
    private UUID groupId;

    @Column(nullable = false)
    private boolean closed;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "start_times", nullable = false)
    private LocalTime[] startTimes = new LocalTime[0];

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public SlotOverrideView toView() {
        return new SlotOverrideView(id, date, groupId, closed, Arrays.asList(startTimes));
    }
}
