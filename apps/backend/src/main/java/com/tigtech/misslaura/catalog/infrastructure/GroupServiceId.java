package com.tigtech.misslaura.catalog.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
public record GroupServiceId(
        @Column(name = "group_id") UUID groupId,
        @Column(name = "service_id") UUID serviceId
) implements Serializable {
}
