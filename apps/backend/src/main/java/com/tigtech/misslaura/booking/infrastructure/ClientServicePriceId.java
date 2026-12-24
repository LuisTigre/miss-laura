package com.tigtech.misslaura.booking.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
public record ClientServicePriceId(
        @Column(name = "client_id") UUID clientId,
        @Column(name = "service_id") UUID serviceId
) implements Serializable {
}
