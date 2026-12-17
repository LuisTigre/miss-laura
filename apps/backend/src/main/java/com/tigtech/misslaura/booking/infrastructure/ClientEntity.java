package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.ClientView;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "client")
@Getter
@Setter
@NoArgsConstructor
public class ClientEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 160)
    private String fullName;

    @Column(length = 40)
    private String phone;

    @Column(length = 200)
    private String email;

    @Column(length = 80)
    private String instagram;

    @Column(columnDefinition = "text")
    private String notes;

    /** The client group whose rules and slots she inherits. */
    @Column(name = "group_id")
    private UUID groupId;

    /** When true the server refuses online bookings from her phone or email, whatever link is used. */
    @Column(name = "booking_blocked", nullable = false)
    private boolean bookingBlocked;

    @Column(name = "show_prices")
    private Boolean showPrices;

    @Column(name = "min_notice_minutes")
    private Integer minNoticeMinutes;

    @Column(name = "max_advance_days")
    private Integer maxAdvanceDays;

    @Column(name = "cancellation_notice_hours")
    private Integer cancellationNoticeHours;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_selection", length = 16)
    private ServiceSelection serviceSelection;

    @Column(name = "default_service_id")
    private UUID defaultServiceId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    /** The client level of the rule chain: her own overrides, null where she inherits. */
    public RuleSet ruleSet() {
        return new RuleSet(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, null, serviceSelection,
                defaultServiceId, null);
    }

    public void applyRules(RuleSet rules) {
        showPrices = rules.showPrices();
        minNoticeMinutes = rules.minNoticeMinutes();
        maxAdvanceDays = rules.maxAdvanceDays();
        cancellationNoticeHours = rules.cancellationNoticeHours();
        serviceSelection = rules.serviceSelection();
        defaultServiceId = rules.defaultServiceId();
    }

    public ClientView toView() {
        return new ClientView(id, fullName, phone, email, instagram, notes, createdAt, groupId, bookingBlocked, ruleSet());
    }
}
