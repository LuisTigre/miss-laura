package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.booking.domain.ClientView;
import com.tigtech.misslaura.booking.domain.ConsentSource;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.tigtech.misslaura.catalog.infrastructure.RuleColumns;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "client")
@Getter
@Setter
@NoArgsConstructor
public class ClientEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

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

    /** The language she last booked in ("en", "pt" or "pl"); her messages are written in it. Null until she books online. */
    @Column(length = 2)
    private String language;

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

    @Column(name = "deposit_cents")
    private Integer depositCents;

    @Column(name = "ask_agreed_price")
    private Boolean askAgreedPrice;

    @Column(name = "survey_id")
    private UUID surveyId;

    @Column(name = "no_survey")
    private Boolean noSurvey;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "payment_modes")
    private String[] paymentModes;

    @Column(name = "marketing_consent", nullable = false)
    private boolean marketingConsent;

    @Column(name = "marketing_consent_at")
    private Instant marketingConsentAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "marketing_consent_source", length = 16)
    private ConsentSource marketingConsentSource;

    /** Birthday as day and month only (no year); used for nothing but birthday points. */
    @Column(name = "birthday_month")
    private Integer birthdayMonth;

    @Column(name = "birthday_day")
    private Integer birthdayDay;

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
                defaultServiceId, null, askAgreedPrice, surveyId, noSurvey, RuleColumns.toModes(paymentModes), null, null, null,
                depositCents);
    }

    public void applyRules(RuleSet rules) {
        showPrices = rules.showPrices();
        minNoticeMinutes = rules.minNoticeMinutes();
        maxAdvanceDays = rules.maxAdvanceDays();
        cancellationNoticeHours = rules.cancellationNoticeHours();
        serviceSelection = rules.serviceSelection();
        defaultServiceId = rules.defaultServiceId();
        depositCents = rules.depositCents();
        askAgreedPrice = rules.askAgreedPrice();
        surveyId = rules.surveyId();
        noSurvey = rules.noSurvey();
        paymentModes = RuleColumns.toNames(rules.paymentModes());
    }

    /** Records consent given now; a client who already agreed keeps her original date and source. */
    public void grantMarketingConsent(ConsentSource source, Instant now) {
        if (marketingConsent) {
            return;
        }
        marketingConsent = true;
        marketingConsentAt = now;
        marketingConsentSource = source;
    }

    public void withdrawMarketingConsent() {
        marketingConsent = false;
        marketingConsentAt = null;
        marketingConsentSource = null;
    }

    public ClientView toView() {
        return new ClientView(id, fullName, phone, email, instagram, notes, createdAt, groupId, bookingBlocked, ruleSet(),
                marketingConsent, marketingConsentAt, marketingConsentSource, birthdayMonth, birthdayDay);
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }
}
