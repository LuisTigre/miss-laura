package com.tigtech.misslaura.notifications.api;

import io.swagger.v3.oas.annotations.media.Schema;
import com.tigtech.misslaura.notifications.application.CalendarSyncService;
import com.tigtech.misslaura.notifications.application.NotificationLogService;
import com.tigtech.misslaura.notifications.application.NotificationSettingsService;
import com.tigtech.misslaura.notifications.domain.EmailSender;
import com.tigtech.misslaura.notifications.domain.SmsSender;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/notifications")
@Tag(name = "Owner: notifications")
public class OwnerNotificationController {

    private final NotificationSettingsService settings;
    private final NotificationLogService log;
    private final EmailSender emailSender;
    private final SmsSender smsSender;
    private final CalendarSyncService calendar;

    public OwnerNotificationController(NotificationSettingsService settings, NotificationLogService log, EmailSender emailSender,
                                       SmsSender smsSender, CalendarSyncService calendar) {
        this.settings = settings;
        this.log = log;
        this.emailSender = emailSender;
        this.smsSender = smsSender;
        this.calendar = calendar;
    }

    public record SettingsBody(
            @Size(max = 200) String ownerEmail,
            boolean emailEnabled,
            boolean ownerCopyEnabled,
            boolean reminderEmailEnabled,
            @Min(1) @Max(168) int reminderHours,
            Boolean reminderSmsEnabled,
            Boolean calendarSyncEnabled,
            Boolean reviewRequestEnabled
    ) {

        NotificationSettings toDomain() {
            return new NotificationSettings(ownerEmail, emailEnabled, ownerCopyEnabled, reminderEmailEnabled, reminderHours,
                    Boolean.TRUE.equals(reminderSmsEnabled), Boolean.TRUE.equals(calendarSyncEnabled),
                    reviewRequestEnabled == null || reviewRequestEnabled);
        }
    }

    /** What the screen needs: the choices, which address copies go to, and whether the email provider is connected. */
    public record SettingsResponse(
            String ownerEmail,
            String effectiveOwnerEmail,
            boolean emailEnabled,
            boolean ownerCopyEnabled,
            boolean reminderEmailEnabled,
            int reminderHours,
            boolean reminderSmsEnabled,
            boolean calendarSyncEnabled,
            boolean reviewRequestEnabled,
            boolean emailProviderConfigured,
            boolean smsProviderConfigured,
            boolean calendarConfigured,
            String calendarId,
            String serviceAccountEmail
    ) {
    }

    public record LogEntry(UUID id, String kind, String channel, String status, String recipient, Instant sendAt,
                           Instant sentAt, int attempts, String lastError, String clientName, String serviceName,
                           Instant appointmentStartAt) {

        static LogEntry from(NotificationEntity n) {
            return new LogEntry(n.getId(), n.getKind().name(), n.getChannel().name(), n.getStatus().name(), n.getRecipient(),
                    n.getSendAt(), n.getSentAt(), n.getAttempts(), n.getLastError(), n.getClientName(), n.getServiceName(),
                    n.getStartAt());
        }
    }

    @GetMapping("/settings")
    @Operation(summary = "Email settings and whether the email provider is connected")
    public SettingsResponse get() {
        return response(settings.get());
    }

    @PutMapping("/settings")
    @Operation(summary = "Update email settings")
    public SettingsResponse update(@Valid @RequestBody SettingsBody body) {
        return response(settings.update(body.toDomain()));
    }

    public record LanguageBody(@Schema(description = "en, pt or pl", example = "pt") String language) {
    }

    @PutMapping("/language")
    @Operation(summary = "Remember the language the owner uses in her panel; her own emails are written in it")
    public LanguageBody language(@RequestBody LanguageBody body) {
        return new LanguageBody(settings.setOwnerLanguage(body.language()));
    }

    @GetMapping("/log")
    @Operation(summary = "Recent messages and how they went")
    public List<LogEntry> recent(@RequestParam(defaultValue = "30") int limit) {
        return log.recent(limit).stream().map(LogEntry::from).toList();
    }

    @PostMapping("/test-email")
    @Operation(summary = "Send a test email to the owner")
    public LogEntry testEmail() {
        return LogEntry.from(log.sendTest());
    }

    @PostMapping("/test-sms")
    @Operation(summary = "Send a test text message to the contact phone of the business")
    public LogEntry testSms() {
        return LogEntry.from(log.sendTestSms());
    }

    public record CalendarCheckResponse(boolean ok, String message) {
    }

    public record CalendarSyncResponse(int queued) {
    }

    @PostMapping("/calendar/check")
    @Operation(summary = "Read the Google calendar once to prove the connection works")
    public CalendarCheckResponse checkCalendar() {
        CalendarSyncService.CheckResult result = calendar.check();
        return new CalendarCheckResponse(result.ok(), result.message());
    }

    @PostMapping("/calendar/sync")
    @Operation(summary = "Add every upcoming confirmed appointment to the Google calendar")
    public CalendarSyncResponse syncCalendar() {
        return new CalendarSyncResponse(calendar.syncUpcoming());
    }

    @PostMapping("/{id}/retry")
    @Operation(summary = "Send a skipped or failed message again")
    public LogEntry retry(@PathVariable UUID id) {
        return LogEntry.from(log.retry(id));
    }

    private SettingsResponse response(NotificationSettings s) {
        CalendarSyncService.Connection connection = calendar.connection();
        return new SettingsResponse(s.ownerEmail(), settings.effectiveOwnerEmail(s), s.emailEnabled(), s.ownerCopyEnabled(),
                s.reminderEmailEnabled(), s.reminderHours(), s.reminderSmsEnabled(), s.calendarSyncEnabled(), s.reviewRequestEnabled(),
                emailSender.configured(), smsSender.configured(), connection.configured(), connection.calendarId(), connection.serviceAccountEmail());
    }
}
