package com.tigtech.misslaura.scheduling.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.scheduling.domain.TimeBlockView;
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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "time_block")
@Getter
@Setter
@NoArgsConstructor
public class TimeBlockEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(length = 200)
    private String reason;

    /** Null: the whole business is closed. Set: only that calendar is off. */
    @Column(name = "calendar_id")
    private UUID calendarId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public TimeBlockView toView() {
        return new TimeBlockView(id, startAt, endAt, reason, calendarId);
    }
}
