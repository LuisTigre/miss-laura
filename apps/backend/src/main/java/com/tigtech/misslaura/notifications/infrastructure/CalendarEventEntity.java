package com.tigtech.misslaura.notifications.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Remembers which calendar event belongs to which appointment, so later changes update it instead of adding another. */
@Entity
@Table(name = "calendar_event")
@Getter
@Setter
@NoArgsConstructor
public class CalendarEventEntity {

    @Id
    @Column(name = "appointment_id")
    private UUID appointmentId;

    @Column(name = "event_id", nullable = false, length = 200)
    private String eventId;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt;

    public CalendarEventEntity(UUID appointmentId, String eventId, Instant syncedAt) {
        this.appointmentId = appointmentId;
        this.eventId = eventId;
        this.syncedAt = syncedAt;
    }
}
