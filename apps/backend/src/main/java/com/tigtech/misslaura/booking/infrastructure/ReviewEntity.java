package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "review")
@Getter
@Setter
@NoArgsConstructor
public class ReviewEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "appointment_id", nullable = false, unique = true)
    private UUID appointmentId;

    @Column(nullable = false)
    private int rating;

    @Column(columnDefinition = "text")
    private String comment;

    @Column(name = "author_name", nullable = false, length = 80)
    private String authorName;

    @Column(name = "client_name", nullable = false, length = 120)
    private String clientName;

    @Column(name = "service_name", nullable = false, length = 120)
    private String serviceName;

    @Column(name = "appointment_start_at", nullable = false)
    private Instant appointmentStartAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private boolean hidden;

    @Column(name = "owner_reply", columnDefinition = "text")
    private String ownerReply;

    @Column(name = "owner_replied_at")
    private Instant ownerRepliedAt;
}
