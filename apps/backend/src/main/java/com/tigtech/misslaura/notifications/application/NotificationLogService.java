package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.notifications.domain.PhoneNumbers;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationStatus;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What the owner sees about messages: the recent list, a test email and retrying one that did not go out. */
@Service
public class NotificationLogService {

    private final NotificationRepository notifications;
    private final NotificationDispatcher dispatcher;
    private final NotificationSettingsService settingsService;
    private final BusinessSettingsService businessSettings;
    private final Clock clock;

    public NotificationLogService(NotificationRepository notifications, NotificationDispatcher dispatcher,
                                  NotificationSettingsService settingsService, BusinessSettingsService businessSettings, Clock clock) {
        this.notifications = notifications;
        this.dispatcher = dispatcher;
        this.settingsService = settingsService;
        this.businessSettings = businessSettings;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<NotificationEntity> recent(int limit) {
        return notifications.findAllByOrderByCreatedAtDesc(PageRequest.of(0, Math.max(1, Math.min(limit, 100))));
    }

    /** Sends a test message to the owner's address right away and returns how it went. */
    public NotificationEntity sendTest() {
        String to = settingsService.effectiveOwnerEmail(settingsService.get());
        if (to == null) {
            throw ApplicationException.badRequest("Add your email address first.");
        }
        Instant now = clock.instant();
        AppointmentSnapshot sample = new AppointmentSnapshot(UUID.randomUUID(), "Sample service", now, now, 0, 0, 0, "PLN",
                "Sample client", null, null, null, "test", false);
        NotificationEntity test = notifications.save(NotificationEntity.queue(NotificationKind.OWNER_TEST, to, sample, now, now));
        return dispatcher.process(test);
    }

    /** Sends a test text message to the contact phone from the business settings right away. */
    public NotificationEntity sendTestSms() {
        String to = PhoneNumbers.normalize(businessSettings.get().contactPhone());
        if (to == null) {
            throw ApplicationException.badRequest("Add a valid contact phone in the Business settings first.");
        }
        Instant now = clock.instant();
        AppointmentSnapshot sample = new AppointmentSnapshot(UUID.randomUUID(), "Sample service", now, now, 0, 0, 0, "PLN",
                "Sample client", null, null, null, "test", false);
        NotificationEntity test = notifications.save(NotificationEntity.queue(NotificationKind.OWNER_TEST_SMS, to, sample, now, now));
        return dispatcher.process(test);
    }

    /** Puts a skipped or failed message back in the queue and tries it now. */
    public NotificationEntity retry(UUID id) {
        NotificationEntity n = notifications.findById(id).orElseThrow(() -> ApplicationException.notFound("Message not found."));
        if (n.getStatus() != NotificationStatus.FAILED && n.getStatus() != NotificationStatus.SKIPPED) {
            throw ApplicationException.conflict("Only a message that did not go out can be sent again.");
        }
        n.setStatus(NotificationStatus.PENDING);
        n.setAttempts(0);
        n.setLastError(null);
        n.setSendAt(clock.instant());
        return dispatcher.process(notifications.save(n));
    }
}
