package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.StoredAnswer;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.notifications.domain.CalendarGateway;
import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.notifications.domain.NotificationPolicy;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationStatus;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import com.tigtech.misslaura.shared.events.BookingContent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Queues calendar changes and answers the owner's questions about the connection. */
@Service
public class CalendarSyncService {

    static final String TARGET = "Google Calendar";
    private static final List<NotificationKind> KINDS = List.of(NotificationKind.CALENDAR_UPSERT, NotificationKind.CALENDAR_DELETE);
    private static final Duration SYNC_AHEAD = Duration.ofDays(365);

    public record Connection(boolean configured, String calendarId, String serviceAccountEmail) {
    }

    public record CheckResult(boolean ok, String message) {
    }

    private final CalendarGateway gateway;
    private final TenantDirectory tenants;
    private final NotificationRepository notifications;
    private final NotificationSettingsService settingsService;
    private final AppointmentManagementService appointments;
    private final Clock clock;

    public CalendarSyncService(CalendarGateway gateway, TenantDirectory tenants, NotificationRepository notifications, NotificationSettingsService settingsService,
                               AppointmentManagementService appointments, Clock clock) {
        this.gateway = gateway;
        this.tenants = tenants;
        this.notifications = notifications;
        this.settingsService = settingsService;
        this.appointments = appointments;
        this.clock = clock;
    }

    public Connection connection() {
        if (!configured()) {
            return new Connection(false, null, null);
        }
        return new Connection(true, gateway.calendarId(), gateway.serviceAccountEmail());
    }

    /** The Google Calendar on the server is the first business's; the others have none for now. */
    private boolean configured() {
        return gateway.configured() && tenants.currentIsLegacy();
    }

    /** Reads the calendar once to show that sharing and credentials are right. */
    public CheckResult check() {
        if (!configured()) {
            return new CheckResult(false, "Google Calendar is not set up on the server yet.");
        }
        try {
            return new CheckResult(true, "Connected to \"" + gateway.check() + "\".");
        } catch (DeliveryException e) {
            return new CheckResult(false, e.getMessage());
        }
    }

    /** Makes sure the event for this appointment is created or updated. Replaces a change that is still waiting. */
    @Transactional
    public void queueUpsert(AppointmentSnapshot a, NotificationSettings settings) {
        queue(NotificationKind.CALENDAR_UPSERT, a, settings);
    }

    /** Makes sure the event for this appointment is removed. Replaces a change that is still waiting. */
    @Transactional
    public void queueDelete(AppointmentSnapshot a, NotificationSettings settings) {
        queue(NotificationKind.CALENDAR_DELETE, a, settings);
    }

    /** Adds every upcoming confirmed appointment to the calendar. Returns how many were queued. */
    @Transactional
    public int syncUpcoming() {
        NotificationSettings settings = settingsService.get();
        if (!settings.calendarSyncEnabled()) {
            throw ApplicationException.conflict("Turn calendar sync on first.");
        }
        Instant now = clock.instant();
        List<AppointmentView> upcoming = appointments.list(now, now.plus(SYNC_AHEAD), AppointmentStatus.CONFIRMED);
        for (AppointmentView a : upcoming) {
            queueUpsert(snapshot(a), settings);
        }
        return upcoming.size();
    }

    private void queue(NotificationKind kind, AppointmentSnapshot a, NotificationSettings settings) {
        if (!NotificationPolicy.allowed(kind, settings)) {
            return;
        }
        for (NotificationEntity pending : notifications.findByAppointmentIdAndStatusAndKindIn(a.appointmentId(), NotificationStatus.PENDING, KINDS)) {
            pending.setStatus(NotificationStatus.CANCELLED);
            notifications.save(pending);
        }
        Instant now = clock.instant();
        notifications.save(NotificationEntity.queue(kind, TARGET, a, now, now));
    }

    private static AppointmentSnapshot snapshot(AppointmentView a) {
        return new AppointmentSnapshot(a.id(), a.serviceName(), a.startAt(), a.endAt(), a.priceCents(), a.depositCents(), a.paidCents(), "PLN",
                a.clientName(), a.clientPhone(), a.clientEmail(), a.clientNotes(), a.cancelToken(), a.source() == AppointmentSource.OWNER,
                new BookingContent(null, true, a.agreedPriceCents(), a.paymentMode() == null ? null : a.paymentMode().name(), null,
                        answersSummary(a), null, null, false, false));
    }

    private static String answersSummary(AppointmentView a) {
        String summary = a.answers().values().stream().sorted(java.util.Comparator.comparingInt(StoredAnswer::order))
                .map(x -> x.label() + ": " + x.text()).collect(java.util.stream.Collectors.joining("\n"));
        return summary.isBlank() ? null : summary;
    }
}
