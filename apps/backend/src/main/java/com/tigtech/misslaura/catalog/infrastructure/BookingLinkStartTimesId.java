package com.tigtech.misslaura.catalog.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

@Embeddable
public record BookingLinkStartTimesId(
        @Column(name = "link_id") UUID linkId,
        @Column(name = "slot_date") LocalDate date
) implements Serializable {
}
