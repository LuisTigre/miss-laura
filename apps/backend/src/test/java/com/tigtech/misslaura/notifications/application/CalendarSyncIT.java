package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.application.AppointmentServicesService;
import com.tigtech.misslaura.booking.application.OwnerBookingCommand;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.notifications.domain.CalendarEvent;
import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.CalendarEventRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationStatus;
import com.tigtech.misslaura.support.BookingFixture;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.support.MutableClock;
import com.tigtech.misslaura.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** "Now" is Monday 2027-01-04 08:00 Warsaw. */
@SpringBootTest
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, BookingFixture.class})
@Transactional
class CalendarSyncIT {

    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";
    private static final String WEDNESDAY_9 = "2027-01-06T08:00:00Z";

    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    AppointmentManagementService management;
    @Autowired
    AppointmentServicesService servicesDone;
    @Autowired
    NotificationRepository notifications;
    @Autowired
    CalendarEventRepository mappings;
    @Autowired
    NotificationSettingsService settings;
    @Autowired
    NotificationDispatcher dispatcher;
    @Autowired
    NotificationLogService logService;
    @Autowired
    CalendarSyncService calendarSync;
    @Autowired
    RecordingCalendarGateway calendar;
    @Autowired
    MutableClock clock;

    private ServiceView braids;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        calendar.reset();
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        fixture.openWeek(week);
        syncOn(true);
    }

    private void syncOn(boolean on) {
        settings.update(new NotificationSettings("laura@example.com", true, true, true, 24, false, on));
    }

    private AppointmentView book(String startAt) {
        return management.create(new OwnerBookingCommand(braids.id(), Instant.parse(startAt), null, "Anna Kowalska", "+48 600 100 200",
                "anna@example.com", "Wants it short", null, null));
    }

    private List<NotificationEntity> queued(NotificationKind kind) {
        return notifications.findAll().stream().filter(n -> n.getKind() == kind).toList();
    }

    @Test
    void nothingIsQueuedWhileSyncIsOff() {
        syncOn(false);

        book(TUESDAY_9);

        assertThat(queued(NotificationKind.CALENDAR_UPSERT)).isEmpty();
    }

    @Test
    void aBookingBecomesAnEventWithTheClientsDetails() {
        AppointmentView booked = book(TUESDAY_9);

        dispatcher.dispatchDue();

        assertThat(calendar.events).hasSize(1);
        CalendarEvent event = calendar.events.values().iterator().next();
        assertThat(event.summary()).isEqualTo("Braids · Anna Kowalska");
        assertThat(event.startAt()).isEqualTo(Instant.parse(TUESDAY_9));
        assertThat(event.zone().getId()).isEqualTo("Europe/Warsaw");
        assertThat(event.description()).contains("+48600100200").contains("anna@example.com").contains("Wants it short").contains("300 zł");
        assertThat(mappings.findById(booked.id())).isPresent();
        assertThat(queued(NotificationKind.CALENDAR_UPSERT).get(0).getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void movingTheAppointmentUpdatesTheSameEvent() {
        AppointmentView booked = book(TUESDAY_9);
        dispatcher.dispatchDue();
        String eventId = mappings.findById(booked.id()).orElseThrow().getEventId();

        management.reschedule(booked.id(), Instant.parse(WEDNESDAY_9));
        dispatcher.dispatchDue();

        assertThat(calendar.events).hasSize(1);
        assertThat(calendar.events.get(eventId).startAt()).isEqualTo(Instant.parse(WEDNESDAY_9));
        assertThat(calendar.calls).containsExactly("create " + eventId, "update " + eventId);
    }

    @Test
    void changingTheDurationUpdatesTheSameEventEndTime() {
        AppointmentView booked = book(TUESDAY_9);
        dispatcher.dispatchDue();
        String eventId = mappings.findById(booked.id()).orElseThrow().getEventId();
        assertThat(calendar.events.get(eventId).endAt()).isEqualTo(booked.endAt());

        ServiceView longer = catalog.create(new ServiceCommand("Long braids", "long-braids", null, 180, 40000, "PLN", "#c2410c", true));
        fixture.syncServices(fixture.group());
        servicesDone.attach(booked.id(), longer.id(), null);
        AppointmentView resized = servicesDone.applyLength(booked.id());
        dispatcher.dispatchDue();

        assertThat(resized.endAt()).isEqualTo(resized.startAt().plusSeconds(180 * 60));
        assertThat(calendar.events).hasSize(1);
        assertThat(calendar.events.get(eventId).startAt()).isEqualTo(booked.startAt());
        assertThat(calendar.events.get(eventId).endAt()).isEqualTo(resized.endAt());
        assertThat(calendar.calls).containsExactly("create " + eventId, "update " + eventId);
    }

    @Test
    void cancellingRemovesTheEventAndForgetsIt() {
        AppointmentView booked = book(TUESDAY_9);
        dispatcher.dispatchDue();

        management.cancel(booked.id());
        dispatcher.dispatchDue();

        assertThat(calendar.events).isEmpty();
        assertThat(mappings.findById(booked.id())).isEmpty();
    }

    @Test
    void aChangeThatNeverLeftIsReplacedByTheNewerOne() {
        AppointmentView booked = book(TUESDAY_9);
        management.reschedule(booked.id(), Instant.parse(WEDNESDAY_9));

        assertThat(queued(NotificationKind.CALENDAR_UPSERT)).extracting(NotificationEntity::getStatus)
                .containsExactlyInAnyOrder(NotificationStatus.CANCELLED, NotificationStatus.PENDING);
        dispatcher.dispatchDue();
        assertThat(calendar.events.values()).extracting(CalendarEvent::startAt).containsExactly(Instant.parse(WEDNESDAY_9));
    }

    @Test
    void cancellingBeforeTheEventWasCreatedLeavesNothingToDo() {
        AppointmentView booked = book(TUESDAY_9);

        management.cancel(booked.id());
        dispatcher.dispatchDue();

        assertThat(calendar.calls).isEmpty();
        NotificationEntity delete = queued(NotificationKind.CALENDAR_DELETE).get(0);
        assertThat(delete.getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        assertThat(delete.getLastError()).contains("never added");
    }

    @Test
    void withoutAGoogleAccountTheChangeIsSkippedAndCanBeSentAgainLater() {
        calendar.configured = false;
        book(TUESDAY_9);

        dispatcher.dispatchDue();

        NotificationEntity upsert = queued(NotificationKind.CALENDAR_UPSERT).get(0);
        assertThat(upsert.getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        assertThat(upsert.getLastError()).contains("Google Calendar is not connected");

        calendar.configured = true;
        assertThat(logService.retry(upsert.getId()).getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(calendar.events).hasSize(1);
    }

    @Test
    void aTemporaryGoogleFailureIsTriedAgain() {
        book(TUESDAY_9);
        calendar.failure = new DeliveryException("Google Calendar create answered 503", false);

        dispatcher.dispatchDue();

        NotificationEntity upsert = queued(NotificationKind.CALENDAR_UPSERT).get(0);
        assertThat(upsert.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(upsert.getAttempts()).isEqualTo(1);

        calendar.failure = null;
        clock.set(TestClockConfig.DEFAULT_NOW.plusSeconds(120));
        dispatcher.dispatchDue();
        assertThat(upsert.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(calendar.events).hasSize(1);
    }

    @Test
    void syncingUpcomingAddsOnlyConfirmedFutureAppointmentsAndNeedsSyncOn() {
        syncOn(false);
        AppointmentView confirmed = book(TUESDAY_9);
        AppointmentView cancelled = book(WEDNESDAY_9);
        management.cancel(cancelled.id());
        assertThatThrownBy(() -> calendarSync.syncUpcoming()).isInstanceOf(ApplicationException.class);

        syncOn(true);
        assertThat(calendarSync.syncUpcoming()).isEqualTo(1);
        dispatcher.dispatchDue();

        assertThat(calendar.events).hasSize(1);
        assertThat(mappings.findById(confirmed.id())).isPresent();
        assertThat(management.get(cancelled.id()).status()).isEqualTo(AppointmentStatus.CANCELLED);

        assertThat(calendarSync.syncUpcoming()).isEqualTo(1);
        dispatcher.dispatchDue();
        assertThat(calendar.events).hasSize(1);
    }

    @Test
    void theConnectionCheckReportsSuccessAndFailureAsText() {
        assertThat(calendarSync.check().ok()).isTrue();
        assertThat(calendarSync.check().message()).contains("Laura");

        calendar.failure = new DeliveryException("Google Calendar read answered 403: forbidden", true);
        assertThat(calendarSync.check().ok()).isFalse();
        assertThat(calendarSync.check().message()).contains("403");

        calendar.configured = false;
        assertThat(calendarSync.check().ok()).isFalse();
    }
}
