package com.tigtech.misslaura.catalog.infrastructure;

import org.hibernate.annotations.TenantId;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalTime;

/** Start times a personal link adds for one date. */
@Entity
@Table(name = "booking_link_start_times")
@Getter
@Setter
@NoArgsConstructor
public class BookingLinkStartTimesEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @EmbeddedId
    private BookingLinkStartTimesId id;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "start_times", nullable = false)
    private LocalTime[] startTimes;

    public BookingLinkStartTimesEntity(BookingLinkStartTimesId id, LocalTime[] startTimes) {
        this.id = id;
        this.startTimes = startTimes;
    }
}
