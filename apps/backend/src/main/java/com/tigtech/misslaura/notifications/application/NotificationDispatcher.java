package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.application.LoyaltyService;
import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import com.tigtech.misslaura.notifications.domain.BusinessInfo;
import com.tigtech.misslaura.notifications.domain.LoyaltyNote;
import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.EmailComposer;
import com.tigtech.misslaura.notifications.domain.EmailSender;
import com.tigtech.misslaura.notifications.domain.Channel;
import com.tigtech.misslaura.notifications.domain.SmsComposer;
import com.tigtech.misslaura.notifications.domain.SmsSender;
import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.notifications.domain.NotificationPolicy;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationProperties;
import com.tigtech.misslaura.notifications.infrastructure.NotificationRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationStatus;
import com.tigtech.misslaura.scheduling.application.BusinessProfileService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.domain.BusinessProfile;
import com.tigtech.misslaura.scheduling.domain.BusinessSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * Sends queued messages that are due. A failed message is tried again with a growing pause, then marked failed.
 * Not transactional on purpose: no database connection is held while waiting for the email provider.
 */
@Service
public class NotificationDispatcher {

    static final int MAX_ATTEMPTS = 5;
    private static final int BATCH = 25;
    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final NotificationRepository notifications;
    private final NotificationSettingsService settingsService;
    private final BusinessSettingsService businessSettings;
    private final BusinessProfileService businessProfile;
    private final NotificationProperties properties;
    private final EmailSender emailSender;
    private final SmsSender smsSender;
    private final CalendarDelivery calendar;
    private final LoyaltyService loyalty;
    private final AppointmentManagementService appointments;
    private final Clock clock;

    public NotificationDispatcher(NotificationRepository notifications, NotificationSettingsService settingsService,
                                  BusinessSettingsService businessSettings, BusinessProfileService businessProfile,
                                  NotificationProperties properties,
                                  EmailSender emailSender, SmsSender smsSender, CalendarDelivery calendar, LoyaltyService loyalty,
                                  AppointmentManagementService appointments, Clock clock) {
        this.loyalty = loyalty;
        this.appointments = appointments;
        this.notifications = notifications;
        this.settingsService = settingsService;
        this.businessSettings = businessSettings;
        this.businessProfile = businessProfile;
        this.properties = properties;
        this.emailSender = emailSender;
        this.smsSender = smsSender;
        this.calendar = calendar;
        this.clock = clock;
    }

    /** Sends everything that is due. Returns how many messages were handled. */
    public int dispatchDue() {
        List<NotificationEntity> due = notifications.findByStatusAndSendAtLessThanEqualOrderBySendAtAsc(
                NotificationStatus.PENDING, clock.instant(), PageRequest.of(0, BATCH));
        for (NotificationEntity n : due) {
            try {
                process(n);
            } catch (RuntimeException e) {
                log.warn("Notification {} could not be processed: {}", n.getId(), e.toString());
            }
        }
        return due.size();
    }

    /** Tries one message now, whatever its schedule. */
    public NotificationEntity process(NotificationEntity n) {
        NotificationSettings settings = settingsService.get();
        Instant now = clock.instant();
        if (n.getRecipient() == null || n.getRecipient().isBlank()) {
            return finish(n, NotificationStatus.SKIPPED, "No recipient address or phone number.");
        }
        if (!NotificationPolicy.allowed(n.getKind(), settings)) {
            return finish(n, NotificationStatus.SKIPPED, "Turned off in notification settings.");
        }
        if (n.getKind().isReminder() && !n.getStartAt().isAfter(now)) {
            return finish(n, NotificationStatus.SKIPPED, "The appointment has already started.");
        }
        Channel channel = n.getChannel();
        boolean configured = switch (channel) {
            case EMAIL -> emailSender.configured();
            case SMS -> smsSender.configured();
            case CALENDAR -> calendar.configured();
        };
        if (!configured) {
            return finish(n, NotificationStatus.SKIPPED, switch (channel) {
                case EMAIL -> "Email is not set up (RESEND_API_KEY is missing).";
                case SMS -> "Text messages are not set up (SMSAPI_TOKEN is missing).";
                case CALENDAR -> "Google Calendar is not connected (Settings › Notifications).";
            });
        }
        try {
            switch (channel) {
                case EMAIL -> emailSender.send(EmailComposer.compose(n.getKind(), snapshotFor(n), businessInfo(), n.getRecipient(), loyaltyNote(n),
                        languageOf(n)));
                case SMS -> smsSender.send(SmsComposer.compose(n.getKind(), snapshotFor(n), businessInfo(), n.getRecipient(), languageOf(n)));
                case CALENDAR -> {
                    String nothingToDo = calendar.deliver(n, businessInfo());
                    if (nothingToDo != null) {
                        return finish(n, NotificationStatus.SKIPPED, nothingToDo);
                    }
                }
            }
        } catch (DeliveryException e) {
            n.setAttempts(n.getAttempts() + 1);
            if (e.permanent() || n.getAttempts() >= MAX_ATTEMPTS) {
                return finish(n, NotificationStatus.FAILED, e.getMessage());
            }
            n.setLastError(truncate(e.getMessage()));
            n.setSendAt(now.plus(Duration.ofMinutes(1L << n.getAttempts())));
            return notifications.save(n);
        }
        n.setAttempts(n.getAttempts() + 1);
        n.setSentAt(now);
        return finish(n, NotificationStatus.SENT, null);
    }

    private NotificationEntity finish(NotificationEntity n, NotificationStatus status, String error) {
        n.setStatus(status);
        n.setLastError(error == null ? null : truncate(error));
        return notifications.save(n);
    }

    /**
     * A reminder is queued when the appointment is booked and may go out a day later. It describes the appointment as it
     * is at send time, including a reward used after booking. Other messages keep the copy stored when they were queued.
     * If the appointment is gone, the stored copy is used.
     */
    private AppointmentSnapshot snapshotFor(NotificationEntity n) {
        if (n.getKind().isReminder() && n.getAppointmentId() != null) {
            return appointments.snapshotForMessage(n.getAppointmentId()).orElseGet(n::snapshot);
        }
        return n.snapshot();
    }

    /**
     * Her points as they are now, for her own confirmation and reminder only, and only when the booking proved who she is.
     * Nothing while the program is off.
     */
    private LoyaltyNote loyaltyNote(NotificationEntity n) {
        boolean clientMail = n.getKind() == NotificationKind.CLIENT_CONFIRMATION || n.getKind() == NotificationKind.CLIENT_REMINDER;
        if (!clientMail || !n.isLoyaltyEligible()) {
            return null;
        }
        return loyalty.standingForMessage(n.getAppointmentId())
                .map(s -> new LoyaltyNote(s.balance(), s.next() == null ? null : s.next().name(),
                        s.next() == null ? null : s.next().pointsToGo()))
                .orElse(null);
    }

    /** The owner's messages in the language of her panel; a client's in the language she booked in, else the owner's. */
    private String languageOf(NotificationEntity n) {
        boolean toOwner = n.getKind().name().startsWith("OWNER_");
        if (!toOwner && n.getLanguage() != null) {
            return n.getLanguage();
        }
        return settingsService.ownerLanguage();
    }

    private BusinessInfo businessInfo() {
        BusinessSettings b = businessSettings.get();
        BusinessProfile p = businessProfile.get();
        NotificationSettings settings = settingsService.get();
        return new BusinessInfo(b.businessName(), b.contactPhone(), b.instagramHandle(), ZoneId.of(b.timeZone()),
                properties.publicUrl(), settingsService.effectiveOwnerEmail(settings), p.logoUrl(), p.brandColor(), p.address());
    }

    private static String truncate(String s) {
        return s.length() > 480 ? s.substring(0, 480) : s;
    }
}
