package com.tigtech.misslaura.identity.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** A Supabase user who runs a business. One user runs one business. */
@Entity
@Table(name = "tenant_member")
@Getter
@Setter
@NoArgsConstructor
public class TenantMemberEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false, length = 16)
    private String role = "OWNER";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public TenantMemberEntity(UUID userId, UUID tenantId, String email, Instant createdAt) {
        this.userId = userId;
        this.tenantId = tenantId;
        this.email = email;
        this.createdAt = createdAt;
    }
}
