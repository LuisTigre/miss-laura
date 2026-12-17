package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "appointment")
@Getter
@Setter
@NoArgsConstructor
public class AppointmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Null for a time-only booking until the owner attaches a service. */
    @Column(name = "service_id")
    private UUID serviceId;

    /** The calendar this appointment occupies, copied from the group at booking time. */
    @Column(name = "calendar_id", nullable = false)
    private UUID calendarId;

    @Column(name = "group_id")
    private UUID groupId;

    @Column(name = "booking_link_id")
    private UUID bookingLinkId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private ClientEntity client;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    /** End of the appointment plus the buffer it was booked with; the database's double-booking guard uses this. */
    @Column(name = "guard_end_at", nullable = false)
    private Instant guardEndAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AppointmentStatus status = AppointmentStatus.CONFIRMED;

    @Column(name = "price_cents", nullable = false)
    private int priceCents;

    @Column(name = "service_name", length = 120)
    private String serviceName;

    @Column(name = "client_notes", columnDefinition = "text")
    private String clientNotes;

    @Column(name = "owner_notes", columnDefinition = "text")
    private String ownerNotes;

    @Column(name = "cancel_token", nullable = false, unique = true, length = 64)
    private String cancelToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AppointmentSource source = AppointmentSource.PUBLIC;

    @Column(name = "deposit_cents", nullable = false)
    private int depositCents;

    @Column(name = "paid_cents", nullable = false)
    private int paidCents;

    @Column(name = "payment_expires_at")
    private Instant paymentExpiresAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Places the appointment in time; {@code buffer} is the pause kept after it. */
    public void place(Instant start, Instant end, Duration buffer) {
        this.startAt = start;
        this.endAt = end;
        this.guardEndAt = end.plus(buffer);
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public AppointmentView toView() {
        return new AppointmentView(id, serviceId, serviceName, client.getId(), client.getFullName(), client.getPhone(),
                client.getEmail(), startAt, endAt, status, priceCents, clientNotes, ownerNotes, cancelToken, source,
                cancelledAt, createdAt, depositCents, paidCents, paymentExpiresAt, calendarId, groupId, bookingLinkId);
    }
}
