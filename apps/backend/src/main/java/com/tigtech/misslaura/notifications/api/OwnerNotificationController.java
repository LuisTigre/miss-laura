package com.tigtech.misslaura.notifications.api;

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

    public OwnerNotificationController(NotificationSettingsService settings, NotificationLogService log, EmailSender emailSender,
                                       SmsSender smsSender) {
        this.settings = settings;
        this.log = log;
        this.emailSender = emailSender;
        this.smsSender = smsSender;
    }

    public record SettingsBody(
            @Size(max = 200) String ownerEmail,
            boolean emailEnabled,
            boolean ownerCopyEnabled,
            boolean reminderEmailEnabled,
            @Min(1) @Max(168) int reminderHours,
            Boolean reminderSmsEnabled
    ) {

        NotificationSettings toDomain() {
            return new NotificationSettings(ownerEmail, emailEnabled, ownerCopyEnabled, reminderEmailEnabled, reminderHours,
                    Boolean.TRUE.equals(reminderSmsEnabled));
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
            boolean emailProviderConfigured,
            boolean smsProviderConfigured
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

    @PostMapping("/{id}/retry")
    @Operation(summary = "Send a skipped or failed message again")
    public LogEntry retry(@PathVariable UUID id) {
        return LogEntry.from(log.retry(id));
    }

    private SettingsResponse response(NotificationSettings s) {
        return new SettingsResponse(s.ownerEmail(), settings.effectiveOwnerEmail(s), s.emailEnabled(), s.ownerCopyEnabled(),
                s.reminderEmailEnabled(), s.reminderHours(), s.reminderSmsEnabled(), emailSender.configured(),
                smsSender.configured());
    }
}
