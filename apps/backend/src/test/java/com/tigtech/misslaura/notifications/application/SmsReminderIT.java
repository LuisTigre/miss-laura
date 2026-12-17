package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.application.OwnerBookingCommand;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationStatus;
import com.tigtech.misslaura.scheduling.application.WeeklyHoursService;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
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

/** "Now" is Monday 2027-01-04 08:00 Warsaw. Tuesday 09:00 Warsaw is 08:00Z, so the reminder is due at 2027-01-04T08:00Z. */
@SpringBootTest
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class})
@Transactional
class SmsReminderIT {

    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";
    private static final String WEDNESDAY_9 = "2027-01-06T08:00:00Z";
    private static final Instant REMINDER_DUE = Instant.parse("2027-01-04T08:00:00Z");

    @Autowired
    CatalogService catalog;
    @Autowired
    WeeklyHoursService weeklyHours;
    @Autowired
    AppointmentManagementService management;
    @Autowired
    NotificationRepository notifications;
    @Autowired
    NotificationSettingsService settings;
    @Autowired
    NotificationDispatcher dispatcher;
    @Autowired
    NotificationLogService logService;
    @Autowired
    RecordingEmailSender emails;
    @Autowired
    RecordingSmsSender sms;
    @Autowired
    MutableClock clock;

    private ServiceView braids;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        emails.reset();
        sms.reset();
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        weeklyHours.replaceWeek(week);
        smsReminders(true);
    }

    private void smsReminders(boolean on) {
        settings.update(new NotificationSettings("laura@example.com", true, true, true, 24, on));
    }

    private AppointmentView book(String startAt, String phone) {
        return management.create(new OwnerBookingCommand(braids.id(), Instant.parse(startAt), null, "Anna Kowalska", phone,
                "anna@example.com", null, null, null));
    }

    private List<NotificationEntity> smsQueued() {
        return notifications.findAll().stream().filter(n -> n.getKind() == NotificationKind.CLIENT_REMINDER_SMS).toList();
    }

    @Test
    void textRemindersAreOffUntilTheOwnerTurnsThemOn() {
        smsReminders(false);

        book(TUESDAY_9, "+48 600 100 200");

        assertThat(smsQueued()).isEmpty();
    }

    @Test
    void aReminderIsQueuedForTheClientsNumberAtTheSameTimeAsTheEmailReminder() {
        book(TUESDAY_9, "600 100 200");

        assertThat(smsQueued()).hasSize(1);
        NotificationEntity reminder = smsQueued().get(0);
        assertThat(reminder.getRecipient()).isEqualTo("+48600100200");
        assertThat(reminder.getSendAt()).isEqualTo(REMINDER_DUE);
        assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.PENDING);
    }

    @Test
    void theTextGoesOutWhenItIsDueAndNotBefore() {
        book(TUESDAY_9, "+48 600 100 200");

        dispatcher.dispatchDue();
        assertThat(sms.sent).isEmpty();

        clock.set(REMINDER_DUE);
        dispatcher.dispatchDue();

        assertThat(sms.sent).hasSize(1);
        assertThat(sms.sent.get(0).to()).isEqualTo("+48600100200");
        assertThat(sms.sent.get(0).text()).contains("reminder of your Braids appointment on Tue 5 Jan at 09:00").contains("/cancel/");
        assertThat(smsQueued().get(0).getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(emails.sent).extracting(m -> m.subject()).anyMatch(s -> s.startsWith("Reminder:"));
    }

    @Test
    void noTextIsQueuedWithoutAPhoneNumber() {
        book(TUESDAY_9, null);

        assertThat(smsQueued()).isEmpty();
    }

    @Test
    void movingOrCancellingDropsThePendingText() {
        AppointmentView moved = book(TUESDAY_9, "+48 600 100 200");
        management.reschedule(moved.id(), Instant.parse(WEDNESDAY_9));

        assertThat(smsQueued()).extracting(NotificationEntity::getStatus)
                .containsExactlyInAnyOrder(NotificationStatus.CANCELLED, NotificationStatus.PENDING);
        assertThat(smsQueued().stream().filter(n -> n.getStatus() == NotificationStatus.PENDING).findFirst().orElseThrow().getSendAt())
                .isEqualTo(Instant.parse("2027-01-05T08:00:00Z"));

        management.cancel(moved.id());

        assertThat(smsQueued()).extracting(NotificationEntity::getStatus).containsOnly(NotificationStatus.CANCELLED);
    }

    @Test
    void switchingTextsOffBeforeTheyAreDueSkipsThem() {
        book(TUESDAY_9, "+48 600 100 200");
        smsReminders(false);
        clock.set(REMINDER_DUE);

        dispatcher.dispatchDue();

        assertThat(smsQueued().get(0).getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        assertThat(sms.sent).isEmpty();
    }

    @Test
    void withoutAProviderTheTextIsSkippedAndCanBeSentAgainOnceItIsSetUp() {
        book(TUESDAY_9, "+48 600 100 200");
        sms.configured = false;
        clock.set(REMINDER_DUE);

        dispatcher.dispatchDue();

        NotificationEntity reminder = smsQueued().get(0);
        assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        assertThat(reminder.getLastError()).contains("SMSAPI_TOKEN");

        sms.configured = true;
        NotificationEntity retried = logService.retry(reminder.getId());

        assertThat(retried.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(sms.sent).hasSize(1);
    }

    @Test
    void aTemporaryFailureIsTriedAgainLaterAndARefusalIsFinal() {
        book(TUESDAY_9, "+48 600 100 200");
        clock.set(REMINDER_DUE);
        sms.failure = new DeliveryException("SMSAPI answered 503", false);

        dispatcher.dispatchDue();

        NotificationEntity reminder = smsQueued().get(0);
        assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(reminder.getAttempts()).isEqualTo(1);

        sms.failure = new DeliveryException("SMSAPI error 13: No correct phone numbers", true);
        clock.set(REMINDER_DUE.plusSeconds(180));
        dispatcher.dispatchDue();

        assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(reminder.getLastError()).contains("13");
    }

    @Test
    void aTextThatWouldArriveAfterTheVisitStartedIsSkipped() {
        book(TUESDAY_9, "+48 600 100 200");
        clock.set(Instant.parse("2027-01-05T08:30:00Z"));

        dispatcher.dispatchDue();

        assertThat(smsQueued().get(0).getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        assertThat(sms.sent).isEmpty();
    }
}
