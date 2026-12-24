package com.tigtech.misslaura.scheduling.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.TenantId;

import java.io.Serializable;
import java.util.UUID;

/** One service a staff member does, when they do not do all of them. */
@Entity
@Table(name = "staff_service")
@Getter
@NoArgsConstructor
public class StaffServiceEntity {

    @Embeddable
    public record Key(@Column(name = "staff_id") UUID staffId, @Column(name = "service_id") UUID serviceId) implements Serializable {
    }

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @EmbeddedId
    private Key key;

    public StaffServiceEntity(UUID staffId, UUID serviceId) {
        this.key = new Key(staffId, serviceId);
    }
}
