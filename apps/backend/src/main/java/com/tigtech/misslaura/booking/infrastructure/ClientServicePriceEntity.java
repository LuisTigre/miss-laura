package com.tigtech.misslaura.booking.infrastructure;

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
