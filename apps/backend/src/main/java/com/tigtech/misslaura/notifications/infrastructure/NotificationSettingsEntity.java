package com.tigtech.misslaura.notifications.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_settings", uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id"}))
@Getter
@Setter
@NoArgsConstructor
public class NotificationSettingsEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private boolean singleton = true;

    @Column(name = "owner_email", length = 200)
    private String ownerEmail;

    /** The language the owner last used in her panel; her own emails are written in it. Null: English. */
    @Column(name = "owner_language", length = 2)
    private String ownerLanguage;

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled = true;

    @Column(name = "owner_copy_enabled", nullable = false)
    private boolean ownerCopyEnabled = true;

    @Column(name = "reminder_email_enabled", nullable = false)
    private boolean reminderEmailEnabled = true;

    @Column(name = "reminder_sms_enabled", nullable = false)
    private boolean reminderSmsEnabled = false;

    @Column(name = "calendar_sync_enabled", nullable = false)
    private boolean calendarSyncEnabled = false;

    @Column(name = "review_request_enabled", nullable = false)
    private boolean reviewRequestEnabled = true;

    @Column(name = "reminder_hours", nullable = false)
    private int reminderHours = 24;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public NotificationSettings toDomain() {
        return new NotificationSettings(ownerEmail, emailEnabled, ownerCopyEnabled, reminderEmailEnabled, reminderHours, reminderSmsEnabled, calendarSyncEnabled, reviewRequestEnabled);
    }

    public void apply(NotificationSettings s, Instant now) {
        this.ownerEmail = s.ownerEmail();
        this.emailEnabled = s.emailEnabled();
        this.ownerCopyEnabled = s.ownerCopyEnabled();
        this.reminderEmailEnabled = s.reminderEmailEnabled();
        this.reminderHours = s.reminderHours();
        this.reminderSmsEnabled = s.reminderSmsEnabled();
        this.calendarSyncEnabled = s.calendarSyncEnabled();
        this.reviewRequestEnabled = s.reviewRequestEnabled();
        this.updatedAt = now;
    }

    public String getOwnerLanguage() {
        return ownerLanguage;
    }

    public void setOwnerLanguage(String ownerLanguage, Instant now) {
        this.ownerLanguage = ownerLanguage;
        this.updatedAt = now;
    }
}
