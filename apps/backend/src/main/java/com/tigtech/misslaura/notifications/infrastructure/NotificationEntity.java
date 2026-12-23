package com.tigtech.misslaura.notifications.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.notifications.domain.Channel;
import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import com.tigtech.misslaura.shared.events.BookingContent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** One queued message and what happened to it. */
@Entity
@Table(name = "notification")
@Getter
@Setter
@NoArgsConstructor
public class NotificationEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private NotificationKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Channel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private NotificationStatus status = NotificationStatus.PENDING;

    @Column(length = 200)
    private String recipient;

    @Column(name = "appointment_id", nullable = false)
    private UUID appointmentId;

    @Column(name = "send_at", nullable = false)
    private Instant sendAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "service_name", nullable = false, length = 120)
    private String serviceName;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "price_cents", nullable = false)
    private int priceCents;

    @Column(name = "deposit_cents", nullable = false)
    private int depositCents;

    @Column(name = "paid_cents", nullable = false)
    private int paidCents;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "client_name", nullable = false, length = 120)
    private String clientName;

    @Column(name = "client_phone", length = 40)
    private String clientPhone;

    @Column(name = "client_email", length = 200)
    private String clientEmail;

    @Column(name = "client_notes", columnDefinition = "text")
    private String clientNotes;

    @Column(name = "cancel_token", nullable = false, length = 64)
    private String cancelToken;

    @Column(name = "booked_by_owner", nullable = false)
    private boolean bookedByOwner;

    @Column(name = "link_name", length = 120)
    private String linkName;

    @Column(name = "show_prices", nullable = false)
    private boolean showPrices = true;

    @Column(name = "agreed_price_cents")
    private Integer agreedPriceCents;

    @Column(name = "payment_mode", length = 16)
    private String paymentMode;

    @Column(name = "manual_payment_instructions", columnDefinition = "text")
    private String manualPaymentInstructions;

    @Column(name = "answers_summary", columnDefinition = "text")
    private String answersSummary;

    @Column(name = "confirmation_message", columnDefinition = "text")
    private String confirmationMessage;

    @Column(name = "welcome_message", columnDefinition = "text")
    private String welcomeMessage;

    @Column(name = "first_booking", nullable = false)
    private boolean firstBooking;

    @Column(name = "loyalty_eligible", nullable = false)
    private boolean loyaltyEligible;

    /** The client's language when the message was queued; null when not known. */
    @Column(length = 2)
    private String language;

    public static NotificationEntity queue(NotificationKind kind, String recipient, AppointmentSnapshot a, Instant sendAt, Instant now) {
        NotificationEntity n = new NotificationEntity();
        n.kind = kind;
        n.channel = kind.channel();
        n.recipient = recipient;
        n.appointmentId = a.appointmentId();
        n.sendAt = sendAt;
        n.createdAt = now;
        n.serviceName = a.displayName();
        n.startAt = a.startAt();
        n.endAt = a.endAt();
        n.priceCents = a.priceCents();
        n.depositCents = a.depositCents();
        n.paidCents = a.paidCents();
        n.currency = a.currency();
        n.clientName = a.clientName();
        n.clientPhone = a.clientPhone();
        n.clientEmail = a.clientEmail();
        n.clientNotes = a.clientNotes();
        n.cancelToken = a.cancelToken();
        n.bookedByOwner = a.bookedByOwner();
        BookingContent c = a.content();
        n.linkName = c.linkName();
        n.showPrices = c.showPrices();
        n.agreedPriceCents = c.agreedPriceCents();
        n.paymentMode = c.paymentMode();
        n.manualPaymentInstructions = c.manualPaymentInstructions();
        n.answersSummary = c.answersSummary();
        n.confirmationMessage = c.confirmationMessage();
        n.welcomeMessage = c.welcomeMessage();
        n.firstBooking = c.firstBooking();
        n.loyaltyEligible = c.loyaltyEligible();
        n.language = c.language();
        return n;
    }

    public AppointmentSnapshot snapshot() {
        return new AppointmentSnapshot(appointmentId, serviceName, startAt, endAt, priceCents, depositCents, paidCents, currency, clientName,
                clientPhone, clientEmail, clientNotes, cancelToken, bookedByOwner,
                new BookingContent(linkName, showPrices, agreedPriceCents, paymentMode, manualPaymentInstructions, answersSummary,
                        confirmationMessage, welcomeMessage, firstBooking, loyaltyEligible, language));
    }

    public String getLanguage() {
        return language;
    }
}
