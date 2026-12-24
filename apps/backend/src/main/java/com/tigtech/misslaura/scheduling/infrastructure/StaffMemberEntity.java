package com.tigtech.misslaura.scheduling.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.time.Instant;
import java.util.UUID;

/** A person who serves clients. A business without any works as one person. */
@Entity
@Table(name = "staff_member")
@Getter
@Setter
@NoArgsConstructor
public class StaffMemberEntity {

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    private UUID id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 7)
    private String color;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** True when they do every service; otherwise only those in staff_service. */
    @Column(name = "all_services", nullable = false)
    private boolean allServices = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public StaffMemberEntity(UUID id, Instant createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }
}
