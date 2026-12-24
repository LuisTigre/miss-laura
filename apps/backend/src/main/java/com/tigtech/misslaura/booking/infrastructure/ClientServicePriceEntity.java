package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A client's own price (and optionally deposit) for one service. */
@Entity
@Table(name = "client_service_price")
@Getter
@Setter
@NoArgsConstructor
public class ClientServicePriceEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @EmbeddedId
    private ClientServicePriceId id;

    @Column(name = "price_cents", nullable = false)
    private int priceCents;

    @Column(name = "deposit_cents")
    private Integer depositCents;

    public ClientServicePriceEntity(ClientServicePriceId id) {
        this.id = id;
    }
}
