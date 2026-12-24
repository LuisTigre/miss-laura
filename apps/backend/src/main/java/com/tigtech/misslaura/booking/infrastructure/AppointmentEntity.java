package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.domain.LoyaltyUse;
import com.tigtech.misslaura.booking.domain.ServiceAttachmentRules;
import com.tigtech.misslaura.booking.domain.ServiceDone;
import com.tigtech.misslaura.booking.domain.StoredAnswer;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import org.hibernate.annotations.BatchSize;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "appointment")
@Getter
@Setter
@NoArgsConstructor
public class AppointmentEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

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

    /** Who does it; null without staff members, or after the staff member was removed. */
    @Column(name = "staff_id")
    private UUID staffId;

    /** Their name when booked, kept after they are removed. */
    @Column(name = "staff_name", length = 80)
    private String staffName;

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

    /** The price Miss Laura and the client agreed beforehand; when set it is the total. */
    @Column(name = "agreed_price_cents")
    private Integer agreedPriceCents;

    /** Survey answers, question id to the answer with its label and type copied at booking time. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "answers")
    private Map<String, StoredAnswer> answers;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_mode", length = 16)
    private PaymentMode paymentMode;

    /** The services recorded as done; the booking-time choice stays in {@link #serviceId}. */
    @OneToMany(mappedBy = "appointment", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, id ASC")
    @BatchSize(size = 100)
    private List<AppointmentServiceEntity> servicesDone = new ArrayList<>();

    /** The loyalty reward used on this appointment, with what it cost and what it took off the total. Null when none. */
    @Column(name = "loyalty_reward_id")
    private UUID loyaltyRewardId;

    @Column(name = "loyalty_reward_name", length = 120)
    private String loyaltyRewardName;

    @Column(name = "loyalty_points_spent")
    private Integer loyaltyPointsSpent;

    @Column(name = "loyalty_discount_cents", nullable = false)
    private int loyaltyDiscountCents;

    /** True when a message about this booking may show the client's points: her identity or her email was already known. */
    @Column(name = "loyalty_visible", nullable = false)
    private boolean loyaltyVisible;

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

    /** The answers keyed by question id, in no particular order (use {@link StoredAnswer#order()}). */
    public Map<UUID, StoredAnswer> answerMap() {
        Map<UUID, StoredAnswer> result = new LinkedHashMap<>();
        if (answers != null) {
            answers.forEach((key, value) -> result.put(UUID.fromString(key), value));
        }
        return result;
    }

    public void setAnswerMap(Map<java.util.UUID, StoredAnswer> given) {
        if (given == null || given.isEmpty()) {
            answers = null;
            return;
        }
        Map<String, StoredAnswer> copy = new LinkedHashMap<>();
        given.forEach((id, answer) -> copy.put(id.toString(), answer));
        answers = copy;
    }

    public List<ServiceDone> doneServices() {
        return servicesDone.stream().map(AppointmentServiceEntity::toView).toList();
    }

    /** The price before any agreed price: the services done when there are some, else the price of what was booked. */
    public int effectivePriceCents() {
        return ServiceAttachmentRules.price(priceCents, doneServices());
    }

    /** The total before a loyalty reward: the agreed price when set, else {@link #effectivePriceCents()}. */
    public int totalBeforeLoyaltyCents() {
        return agreedPriceCents != null ? agreedPriceCents : effectivePriceCents();
    }

    /** What the client pays: the total less the loyalty reward, never below zero. */
    public int totalCents() {
        return ServiceAttachmentRules.afterDiscount(totalBeforeLoyaltyCents(), loyaltyDiscountCents);
    }

    public boolean hasLoyaltyReward() {
        return loyaltyRewardId != null;
    }

    public void useLoyaltyReward(UUID rewardId, String rewardName, int pointsSpent, int discountCents) {
        loyaltyRewardId = rewardId;
        loyaltyRewardName = rewardName;
        loyaltyPointsSpent = pointsSpent;
        loyaltyDiscountCents = discountCents;
    }

    public void clearLoyaltyReward() {
        loyaltyRewardId = null;
        loyaltyRewardName = null;
        loyaltyPointsSpent = null;
        loyaltyDiscountCents = 0;
    }

    public AppointmentView toView() {
        return new AppointmentView(id, serviceId, serviceName, client.getId(), client.getFullName(), client.getPhone(),
                client.getEmail(), startAt, endAt, status, priceCents, clientNotes, ownerNotes, cancelToken, source,
                cancelledAt, createdAt, depositCents, paidCents, paymentExpiresAt, calendarId, groupId, bookingLinkId,
                agreedPriceCents, answers == null ? Map.of() : Map.copyOf(answers), paymentMode, doneServices(),
                loyaltyRewardId == null ? null : new LoyaltyUse(loyaltyRewardId, loyaltyRewardName,
                        loyaltyPointsSpent == null ? 0 : loyaltyPointsSpent, loyaltyDiscountCents), staffId, staffName);
    }
}
