package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.notifications.domain.NotificationPolicy;
import com.tigtech.misslaura.notifications.domain.PhoneNumbers;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationStatus;
import com.tigtech.misslaura.shared.events.AppointmentCancelled;
import com.tigtech.misslaura.shared.events.AppointmentCompleted;
import com.tigtech.misslaura.shared.events.AppointmentConfirmed;
import com.tigtech.misslaura.shared.events.AppointmentRescheduled;
import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import com.tigtech.misslaura.shared.events.AppointmentUpdated;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Turns what happened to an appointment into queued messages. Sending is the dispatcher's job. */
@Component
public class NotificationPlanner {

    private static final List<NotificationKind> REMINDERS = List.of(NotificationKind.CLIENT_REMINDER, NotificationKind.CLIENT_REMINDER_SMS);

    private final NotificationRepository notifications;
    private final NotificationSettingsService settingsService;
    private final CalendarSyncService calendar;
    private final Clock clock;

    public NotificationPlanner(NotificationRepository notifications, NotificationSettingsService settingsService,
                               CalendarSyncService calendar, Clock clock) {
        this.notifications = notifications;
        this.settingsService = settingsService;
        this.calendar = calendar;
        this.clock = clock;
    }

    @EventListener
    @Transactional
    public void onConfirmed(AppointmentConfirmed event) {
        AppointmentSnapshot a = event.appointment();
        NotificationSettings settings = settingsService.get();
        enqueue(NotificationKind.CLIENT_CONFIRMATION, a.clientEmail(), a, clock.instant(), settings);
        if (!a.bookedByOwner()) {
            enqueue(NotificationKind.OWNER_NEW_BOOKING, settingsService.effectiveOwnerEmail(settings), a, clock.instant(), settings);
        }
        scheduleReminder(a, settings);
        calendar.queueUpsert(a, settings);
    }

    @EventListener
    @Transactional
    public void onRescheduled(AppointmentRescheduled event) {
        AppointmentSnapshot a = event.appointment();
        NotificationSettings settings = settingsService.get();
        dropPendingReminders(a);
        enqueue(NotificationKind.CLIENT_RESCHEDULED, a.clientEmail(), a, clock.instant(), settings);
        scheduleReminder(a, settings);
        calendar.queueUpsert(a, settings);
    }

    @EventListener
    @Transactional
    public void onUpdated(AppointmentUpdated event) {
        calendar.queueUpsert(event.appointment(), settingsService.get());
    }

    @EventListener
    @Transactional
    public void onCompleted(AppointmentCompleted event) {
        AppointmentSnapshot a = event.appointment();
        if (notifications.existsByAppointmentIdAndKind(a.appointmentId(), NotificationKind.CLIENT_REVIEW_REQUEST)) {
            return;
        }
        enqueue(NotificationKind.CLIENT_REVIEW_REQUEST, a.clientEmail(), a, clock.instant(), settingsService.get());
    }

    @EventListener
    @Transactional
    public void onCancelled(AppointmentCancelled event) {
        AppointmentSnapshot a = event.appointment();
        NotificationSettings settings = settingsService.get();
        dropPendingReminders(a);
        enqueue(NotificationKind.CLIENT_CANCELLED, a.clientEmail(), a, clock.instant(), settings);
        if (event.byClient()) {
            enqueue(NotificationKind.OWNER_CANCELLED, settingsService.effectiveOwnerEmail(settings), a, clock.instant(), settings);
        }
        calendar.queueDelete(a, settings);
    }

    private void scheduleReminder(AppointmentSnapshot a, NotificationSettings settings) {
        Instant sendAt = a.startAt().minus(Duration.ofHours(settings.reminderHours()));
        if (sendAt.isAfter(clock.instant())) {
            enqueue(NotificationKind.CLIENT_REMINDER, a.clientEmail(), a, sendAt, settings);
            enqueue(NotificationKind.CLIENT_REMINDER_SMS, PhoneNumbers.normalize(a.clientPhone()), a, sendAt, settings);
        }
    }

    private void dropPendingReminders(AppointmentSnapshot a) {
        for (NotificationEntity pending : notifications.findByAppointmentIdAndStatusAndKindIn(a.appointmentId(), NotificationStatus.PENDING, REMINDERS)) {
            pending.setStatus(NotificationStatus.CANCELLED);
            notifications.save(pending);
        }
    }

    private void enqueue(NotificationKind kind, String recipient, AppointmentSnapshot a, Instant sendAt, NotificationSettings settings) {
        if (recipient == null || recipient.isBlank() || !NotificationPolicy.allowed(kind, settings)) {
            return;
        }
        notifications.save(NotificationEntity.queue(kind, recipient.trim(), a, sendAt, clock.instant()));
    }
}
