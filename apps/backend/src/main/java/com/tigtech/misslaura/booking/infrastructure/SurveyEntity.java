package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.booking.domain.SurveyPosition;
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

@Entity
@Table(name = "survey")
@Getter
@Setter
@NoArgsConstructor
public class SurveyEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(columnDefinition = "text")
    private String intro;

    @Enumerated(EnumType.STRING)
    @Column(name = "position", nullable = false, length = 16)
    private SurveyPosition position = SurveyPosition.AFTER_TIME;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
