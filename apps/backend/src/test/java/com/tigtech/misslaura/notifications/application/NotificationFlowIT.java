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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "Now" is Monday 2027-01-04 08:00 Warsaw. Tuesday 09:00 Warsaw is 08:00Z. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class})
@Transactional
class NotificationFlowIT {

    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";
    private static final String LATER_THIS_WEEK = "2027-01-06T08:00:00Z";

    @Autowired
    MockMvc mvc;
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
    RecordingEmailSender sender;
    @Autowired
    MutableClock clock;

    private ServiceView braids;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        sender.reset();
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        weeklyHours.replaceWeek(week);
        settings.update(new NotificationSettings("laura@example.com", true, true, true, 24));
    }

    private String publicBooking(String startAt, String email) throws Exception {
        String emailJson = email == null ? "null" : "\"" + email + "\"";
        String body = mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceSlug": "braids", "startAt": "%s", "fullName": "Anna Kowalska", "phone": "+48 600 100 200", "email": %s}
                                """.formatted(startAt, emailJson)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"cancelToken\":\"([^\"]+)\".*", "$1");
    }

    private List<NotificationEntity> queued(NotificationKind kind) {
        return notifications.findAll().stream().filter(n -> n.getKind() == kind).toList();
    }

    @Test
    void aPublicBookingQueuesAConfirmationAnOwnerCopyAndAReminder() throws Exception {
        publicBooking(TUESDAY_9, "anna@example.com");

        assertThat(notifications.findAll()).extracting(NotificationEntity::getKind)
                .containsExactlyInAnyOrder(NotificationKind.CLIENT_CONFIRMATION, NotificationKind.OWNER_NEW_BOOKING, NotificationKind.CLIENT_REMINDER);
        assertThat(queued(NotificationKind.CLIENT_CONFIRMATION).get(0).getRecipient()).isEqualTo("anna@example.com");
        assertThat(queued(NotificationKind.OWNER_NEW_BOOKING).get(0).getRecipient()).isEqualTo("laura@example.com");
        assertThat(queued(NotificationKind.CLIENT_REMINDER).get(0).getSendAt()).isEqualTo(Instant.parse("2027-01-04T08:00:00Z"));
    }

    @Test
    void dueMessagesGoOutAndTheReminderWaitsForItsTime() throws Exception {
        publicBooking(TUESDAY_9, "anna@example.com");

        assertThat(dispatcher.dispatchDue()).isEqualTo(2);
        assertThat(sender.sent).extracting(m -> m.to()).containsExactlyInAnyOrder("anna@example.com", "laura@example.com");
        assertThat(queued(NotificationKind.CLIENT_REMINDER).get(0).getStatus()).isEqualTo(NotificationStatus.PENDING);

        clock.set(Instant.parse("2027-01-04T08:00:00Z"));
        assertThat(dispatcher.dispatchDue()).isEqualTo(1);

        assertThat(sender.sent).hasSize(3);
        assertThat(sender.sent.get(2).subject()).startsWith("Reminder:");
        assertThat(queued(NotificationKind.CLIENT_REMINDER).get(0).getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void noReminderIsQueuedWhenTheVisitIsCloserThanTheReminderTime() throws Exception {
        settings.update(new NotificationSettings("laura@example.com", true, true, true, 48));

        publicBooking(TUESDAY_9, "anna@example.com");

        assertThat(queued(NotificationKind.CLIENT_REMINDER)).isEmpty();
    }

    @Test
    void aBookingWithoutAnEmailOnlyNotifiesTheOwner() throws Exception {
        publicBooking(TUESDAY_9, null);

        assertThat(notifications.findAll()).extracting(NotificationEntity::getKind).containsExactly(NotificationKind.OWNER_NEW_BOOKING);
    }

    @Test
    void whenTheOwnerBooksThereIsNoCopyToTheOwner() {
        management.create(new OwnerBookingCommand(braids.id(), Instant.parse(TUESDAY_9), null, "Anna Kowalska", "+48 600 100 200",
                "anna@example.com", null, null, null));

        assertThat(notifications.findAll()).extracting(NotificationEntity::getKind)
                .containsExactlyInAnyOrder(NotificationKind.CLIENT_CONFIRMATION, NotificationKind.CLIENT_REMINDER);
    }

    @Test
    void turnedOffMessagesAreNotQueued() throws Exception {
        settings.update(new NotificationSettings("laura@example.com", true, false, false, 24));

        publicBooking(TUESDAY_9, "anna@example.com");

        assertThat(notifications.findAll()).extracting(NotificationEntity::getKind).containsExactly(NotificationKind.CLIENT_CONFIRMATION);
    }

    @Test
    void switchingEmailOffBeforeTheReminderIsDueSkipsIt() throws Exception {
        publicBooking(TUESDAY_9, "anna@example.com");
        settings.update(new NotificationSettings("laura@example.com", true, true, false, 24));
        clock.set(Instant.parse("2027-01-04T08:00:00Z"));

        dispatcher.dispatchDue();

        NotificationEntity reminder = queued(NotificationKind.CLIENT_REMINDER).get(0);
        assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        assertThat(sender.sent).extracting(m -> m.subject()).noneMatch(s -> s.startsWith("Reminder"));
    }

    @Test
    void theClientCancellingDropsTheReminderAndTellsBothSides() throws Exception {
        String token = publicBooking(TUESDAY_9, "anna@example.com");

        mvc.perform(post("/api/public/appointments/" + token + "/cancel")).andExpect(status().isOk());

        assertThat(queued(NotificationKind.CLIENT_REMINDER).get(0).getStatus()).isEqualTo(NotificationStatus.CANCELLED);
        assertThat(queued(NotificationKind.CLIENT_CANCELLED)).hasSize(1);
        assertThat(queued(NotificationKind.OWNER_CANCELLED)).hasSize(1);
        dispatcher.dispatchDue();
        assertThat(sender.sent).extracting(m -> m.subject()).anyMatch(s -> s.startsWith("Cancelled by client"));
    }

    @Test
    void theOwnerCancellingOnlyTellsTheClient() {
        AppointmentView booked = management.create(new OwnerBookingCommand(braids.id(), Instant.parse(TUESDAY_9), null, "Anna Kowalska",
                null, "anna@example.com", null, null, null));

        management.cancel(booked.id());

        assertThat(queued(NotificationKind.CLIENT_CANCELLED)).hasSize(1);
        assertThat(queued(NotificationKind.OWNER_CANCELLED)).isEmpty();
        assertThat(queued(NotificationKind.CLIENT_REMINDER).get(0).getStatus()).isEqualTo(NotificationStatus.CANCELLED);
    }

    @Test
    void movingAnAppointmentReplacesTheReminder() {
        AppointmentView booked = management.create(new OwnerBookingCommand(braids.id(), Instant.parse(TUESDAY_9), null, "Anna Kowalska",
                null, "anna@example.com", null, null, null));

        management.reschedule(booked.id(), Instant.parse(LATER_THIS_WEEK));

        List<NotificationEntity> reminders = queued(NotificationKind.CLIENT_REMINDER);
        assertThat(reminders).extracting(NotificationEntity::getStatus)
                .containsExactlyInAnyOrder(NotificationStatus.CANCELLED, NotificationStatus.PENDING);
        assertThat(reminders.stream().filter(r -> r.getStatus() == NotificationStatus.PENDING).findFirst().orElseThrow().getSendAt())
                .isEqualTo(Instant.parse("2027-01-05T08:00:00Z"));
        NotificationEntity moved = queued(NotificationKind.CLIENT_RESCHEDULED).get(0);
        assertThat(moved.getStartAt()).isEqualTo(Instant.parse(LATER_THIS_WEEK));
    }

    @Test
    void aTemporaryFailureIsTriedAgainWithAPauseThenSucceeds() throws Exception {
        publicBooking(TUESDAY_9, null);
        sender.failure = new DeliveryException("Resend answered 503", false);

        dispatcher.dispatchDue();

        NotificationEntity copy = queued(NotificationKind.OWNER_NEW_BOOKING).get(0);
        assertThat(copy.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(copy.getAttempts()).isEqualTo(1);
        assertThat(copy.getLastError()).contains("503");
        assertThat(copy.getSendAt()).isEqualTo(TestClockConfig.DEFAULT_NOW.plus(Duration.ofMinutes(2)));

        assertThat(dispatcher.dispatchDue()).isZero();
        sender.failure = null;
        clock.set(TestClockConfig.DEFAULT_NOW.plus(Duration.ofMinutes(2)));
        assertThat(dispatcher.dispatchDue()).isEqualTo(1);
        assertThat(copy.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(copy.getLastError()).isNull();
    }

    @Test
    void aPermanentFailureIsNotRetried() throws Exception {
        publicBooking(TUESDAY_9, null);
        sender.failure = new DeliveryException("Resend answered 422", true);

        dispatcher.dispatchDue();

        NotificationEntity copy = queued(NotificationKind.OWNER_NEW_BOOKING).get(0);
        assertThat(copy.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(copy.getLastError()).contains("422");
    }

    @Test
    void aMessageGivesUpAfterTheLastAttempt() throws Exception {
        publicBooking(TUESDAY_9, null);
        sender.failure = new DeliveryException("Resend answered 500", false);

        Instant now = TestClockConfig.DEFAULT_NOW;
        for (int i = 0; i < NotificationDispatcher.MAX_ATTEMPTS; i++) {
            clock.set(now);
            dispatcher.dispatchDue();
            now = now.plus(Duration.ofHours(1));
        }

        assertThat(queued(NotificationKind.OWNER_NEW_BOOKING).get(0).getStatus()).isEqualTo(NotificationStatus.FAILED);
    }

    @Test
    void withoutAnEmailProviderMessagesAreSkippedAndCanBeSentLater() throws Exception {
        publicBooking(TUESDAY_9, null);
        sender.configured = false;

        dispatcher.dispatchDue();

        NotificationEntity copy = queued(NotificationKind.OWNER_NEW_BOOKING).get(0);
        assertThat(copy.getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        assertThat(copy.getLastError()).contains("RESEND_API_KEY");
        assertThat(sender.sent).isEmpty();

        sender.configured = true;
        NotificationEntity retried = logService.retry(copy.getId());

        assertThat(retried.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(sender.sent).hasSize(1);
    }

    @Test
    void onlyMessagesThatDidNotGoOutCanBeRetried() throws Exception {
        publicBooking(TUESDAY_9, null);
        dispatcher.dispatchDue();
        UUID sentId = queued(NotificationKind.OWNER_NEW_BOOKING).get(0).getId();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> logService.retry(sentId))
                .hasMessageContaining("did not go out");
    }

    @Test
    void finishingAnAppointmentAsksTheClientForAReviewOnce() {
        AppointmentView booked = management.create(new OwnerBookingCommand(braids.id(), Instant.parse(TUESDAY_9), null, "Anna Kowalska",
                null, "anna@example.com", null, null, null));

        management.changeStatus(booked.id(), com.tigtech.misslaura.booking.domain.AppointmentStatus.COMPLETED);
        management.changeStatus(booked.id(), com.tigtech.misslaura.booking.domain.AppointmentStatus.CONFIRMED);
        management.changeStatus(booked.id(), com.tigtech.misslaura.booking.domain.AppointmentStatus.COMPLETED);

        assertThat(queued(NotificationKind.CLIENT_REVIEW_REQUEST)).hasSize(1);
        NotificationEntity request = queued(NotificationKind.CLIENT_REVIEW_REQUEST).get(0);
        assertThat(request.getRecipient()).isEqualTo("anna@example.com");
        assertThat(request.getSendAt()).isEqualTo(TestClockConfig.DEFAULT_NOW);
        dispatcher.dispatchDue();
        assertThat(sender.sent).extracting(m -> m.subject()).anyMatch(s -> s.startsWith("How was your visit"));
        assertThat(sender.sent.get(sender.sent.size() - 1).text()).contains("/review/" + request.getCancelToken());
    }

    @Test
    void noReviewRequestWithoutAnEmailOrWhenSwitchedOff() {
        AppointmentView noEmail = management.create(new OwnerBookingCommand(braids.id(), Instant.parse(TUESDAY_9), null, "Anna Kowalska",
                "+48 600 100 200", null, null, null, null));
        management.changeStatus(noEmail.id(), com.tigtech.misslaura.booking.domain.AppointmentStatus.COMPLETED);
        assertThat(queued(NotificationKind.CLIENT_REVIEW_REQUEST)).isEmpty();

        settings.update(new NotificationSettings("laura@example.com", true, true, true, 24, false, false, false));
        AppointmentView other = management.create(new OwnerBookingCommand(braids.id(), Instant.parse(LATER_THIS_WEEK), null, "Ewa Lis",
                null, "ewa@example.com", null, null, null));
        management.changeStatus(other.id(), com.tigtech.misslaura.booking.domain.AppointmentStatus.COMPLETED);
        assertThat(queued(NotificationKind.CLIENT_REVIEW_REQUEST)).isEmpty();
    }
}
