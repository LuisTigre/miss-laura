package com.tigtech.misslaura.scheduling.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.scheduling.domain.BusinessProfile;
import com.tigtech.misslaura.scheduling.domain.BusinessSettings;
import jakarta.persistence.Column;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.tigtech.misslaura.catalog.infrastructure.RuleColumns;

@Entity
@Table(name = "business_settings", uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id"}))
@Getter
@Setter
@NoArgsConstructor
public class BusinessSettingsEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private boolean singleton = true;

    @Column(name = "business_name", nullable = false, length = 120)
    private String businessName = "Miss Laura";

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone = "Europe/Warsaw";

    @Column(name = "slot_interval_minutes", nullable = false)
    private int slotIntervalMinutes = 15;

    @Column(name = "min_notice_minutes", nullable = false)
    private int minNoticeMinutes = 720;

    @Column(name = "max_advance_days", nullable = false)
    private int maxAdvanceDays = 60;

    @Column(name = "buffer_minutes", nullable = false)
    private int bufferMinutes;

    @Column(name = "cancellation_notice_hours", nullable = false)
    private int cancellationNoticeHours = 24;

    @Column(name = "booking_intro", columnDefinition = "text")
    private String bookingIntro;

    @Column(name = "contact_phone", length = 40)
    private String contactPhone;

    @Column(name = "instagram_handle", length = 80)
    private String instagramHandle;

    @Column(name = "show_prices", nullable = false)
    private boolean showPrices = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_selection", nullable = false, length = 16)
    private ServiceSelection serviceSelection = ServiceSelection.TIME_ONLY;

    @Column(name = "default_service_id")
    private UUID defaultServiceId;

    @Column(name = "time_only_duration_minutes", nullable = false)
    private int timeOnlyDurationMinutes = 360;

    @Column(name = "ask_agreed_price", nullable = false)
    private boolean askAgreedPrice;

    @Column(name = "survey_id")
    private UUID surveyId;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "payment_modes", nullable = false)
    private String[] paymentModes = {"ONLINE"};

    @Column(name = "manual_payment_instructions", columnDefinition = "text")
    private String manualPaymentInstructions;

    @Column(name = "confirmation_message", columnDefinition = "text")
    private String confirmationMessage;

    @Column(name = "welcome_message", columnDefinition = "text")
    private String welcomeMessage;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Column(name = "brand_color", length = 7)
    private String brandColor;

    @Column(length = 40)
    private String whatsapp;

    @Column(length = 300)
    private String address;

    @Column(name = "default_currency", nullable = false, length = 3)
    private String defaultCurrency = BusinessProfile.DEFAULT_CURRENCY;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public BusinessSettings toDomain() {
        return new BusinessSettings(businessName, timeZone, slotIntervalMinutes, minNoticeMinutes, maxAdvanceDays,
                bufferMinutes, cancellationNoticeHours, bookingIntro, contactPhone, instagramHandle, showPrices, serviceSelection,
                defaultServiceId, timeOnlyDurationMinutes, askAgreedPrice, surveyId, RuleColumns.toModes(paymentModes),
                manualPaymentInstructions, confirmationMessage, welcomeMessage);
    }

    public void apply(BusinessSettings settings) {
        businessName = settings.businessName();
        timeZone = settings.timeZone();
        slotIntervalMinutes = settings.slotIntervalMinutes();
        minNoticeMinutes = settings.minNoticeMinutes();
        maxAdvanceDays = settings.maxAdvanceDays();
        bufferMinutes = settings.bufferMinutes();
        cancellationNoticeHours = settings.cancellationNoticeHours();
        bookingIntro = settings.bookingIntro();
        contactPhone = settings.contactPhone();
        instagramHandle = settings.instagramHandle();
        showPrices = settings.showPrices();
        serviceSelection = settings.serviceSelection();
        defaultServiceId = settings.defaultServiceId();
        timeOnlyDurationMinutes = settings.timeOnlyDurationMinutes();
        askAgreedPrice = settings.askAgreedPrice();
        surveyId = settings.surveyId();
        paymentModes = RuleColumns.toNames(settings.paymentModes());
        manualPaymentInstructions = settings.manualPaymentInstructions();
        confirmationMessage = settings.confirmationMessage();
        welcomeMessage = settings.welcomeMessage();
    }

    public BusinessProfile toProfile() {
        return new BusinessProfile(logoUrl, coverUrl, brandColor, whatsapp, address, defaultCurrency);
    }

    public void apply(BusinessProfile profile) {
        logoUrl = profile.logoUrl();
        coverUrl = profile.coverUrl();
        brandColor = profile.brandColor();
        whatsapp = profile.whatsapp();
        address = profile.address();
        defaultCurrency = profile.defaultCurrency();
    }
}
