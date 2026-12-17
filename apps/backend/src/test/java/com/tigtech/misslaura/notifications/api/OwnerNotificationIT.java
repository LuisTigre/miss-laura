package com.tigtech.misslaura.notifications.api;

import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.notifications.application.RecordingCalendarGateway;
import com.tigtech.misslaura.notifications.application.RecordingEmailSender;
import com.tigtech.misslaura.notifications.application.RecordingSmsSender;
import com.tigtech.misslaura.support.MutableClock;
import com.tigtech.misslaura.support.TestClockConfig;
import com.tigtech.misslaura.support.Users;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class})
@Transactional
class OwnerNotificationIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    RecordingEmailSender sender;
    @Autowired
    RecordingSmsSender smsSender;
    @Autowired
    RecordingCalendarGateway calendar;
    @Autowired
    MutableClock clock;

    @BeforeEach
    void reset() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        sender.reset();
        smsSender.reset();
        calendar.reset();
    }

    private static String settingsJson(String ownerEmail, boolean email, boolean copy, boolean reminder, int hours) {
        return """
                {"ownerEmail": %s, "emailEnabled": %s, "ownerCopyEnabled": %s, "reminderEmailEnabled": %s, "reminderHours": %d}
                """.formatted(ownerEmail == null ? "null" : "\"" + ownerEmail + "\"", email, copy, reminder, hours);
    }

    @Test
    void settingsStartWithEverythingOnAndTheProviderStatusIsShown() throws Exception {
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailEnabled").value(true))
                .andExpect(jsonPath("$.ownerCopyEnabled").value(true))
                .andExpect(jsonPath("$.reminderEmailEnabled").value(true))
                .andExpect(jsonPath("$.reminderHours").value(24))
                .andExpect(jsonPath("$.emailProviderConfigured").value(true));

        sender.configured = false;
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.emailProviderConfigured").value(false));
    }

    @Test
    void theOwnerCanChangeSettings() throws Exception {
        mvc.perform(put("/api/owner/notifications/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson("  laura@example.com ", true, false, true, 48)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerEmail").value("laura@example.com"))
                .andExpect(jsonPath("$.effectiveOwnerEmail").value("laura@example.com"))
                .andExpect(jsonPath("$.ownerCopyEnabled").value(false))
                .andExpect(jsonPath("$.reminderHours").value(48));
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.reminderHours").value(48));
    }

    @Test
    void anInvalidAddressOrReminderTimeIsRejected() throws Exception {
        mvc.perform(put("/api/owner/notifications/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson("not-an-email", true, true, true, 24)))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/notifications/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson(null, true, true, true, 0)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aTestEmailNeedsAnAddressThenGoesOutAndShowsInTheLog() throws Exception {
        mvc.perform(post("/api/owner/notifications/test-email").with(Users.owner())).andExpect(status().isBadRequest());

        mvc.perform(put("/api/owner/notifications/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                .content(settingsJson("laura@example.com", true, true, true, 24))).andExpect(status().isOk());
        mvc.perform(post("/api/owner/notifications/test-email").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.kind").value("OWNER_TEST"));

        assertThat(sender.sent).hasSize(1);
        assertThat(sender.sent.get(0).to()).isEqualTo("laura@example.com");
        mvc.perform(get("/api/owner/notifications/log").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].kind").value("OWNER_TEST"))
                .andExpect(jsonPath("$[0].recipient").value("laura@example.com"));
    }

    @Test
    void aTestEmailShowsWhyItDidNotGoOutWhenTheProviderIsMissing() throws Exception {
        mvc.perform(put("/api/owner/notifications/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                .content(settingsJson("laura@example.com", true, true, true, 24))).andExpect(status().isOk());
        sender.configured = false;

        mvc.perform(post("/api/owner/notifications/test-email").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SKIPPED"))
                .andExpect(jsonPath("$.lastError").value(org.hamcrest.Matchers.containsString("RESEND_API_KEY")));
    }

    @Test
    void textRemindersAreOffByDefaultAndCanBeTurnedOn() throws Exception {
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.reminderSmsEnabled").value(false))
                .andExpect(jsonPath("$.smsProviderConfigured").value(true));

        mvc.perform(put("/api/owner/notifications/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ownerEmail": null, "emailEnabled": true, "ownerCopyEnabled": true, "reminderEmailEnabled": true,
                                 "reminderHours": 24, "reminderSmsEnabled": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reminderSmsEnabled").value(true));
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.reminderSmsEnabled").value(true));

        smsSender.configured = false;
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.smsProviderConfigured").value(false));
    }

    @Test
    void aTestTextNeedsAContactPhoneThenGoesToIt() throws Exception {
        mvc.perform(put("/api/owner/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                .content(businessJson(null))).andExpect(status().isOk());
        mvc.perform(post("/api/owner/notifications/test-sms").with(Users.owner())).andExpect(status().isBadRequest());

        mvc.perform(put("/api/owner/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                .content(businessJson("600 100 773"))).andExpect(status().isOk());
        mvc.perform(post("/api/owner/notifications/test-sms").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.kind").value("OWNER_TEST_SMS"))
                .andExpect(jsonPath("$.channel").value("SMS"));

        assertThat(smsSender.sent).hasSize(1);
        assertThat(smsSender.sent.get(0).to()).isEqualTo("+48600100773");
    }

    @Test
    void aTestTextShowsWhyItDidNotGoOutWhenTheProviderIsMissing() throws Exception {
        mvc.perform(put("/api/owner/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                .content(businessJson("600 100 773"))).andExpect(status().isOk());
        smsSender.configured = false;

        mvc.perform(post("/api/owner/notifications/test-sms").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SKIPPED"))
                .andExpect(jsonPath("$.lastError").value(org.hamcrest.Matchers.containsString("SMSAPI_TOKEN")));
    }

    @Test
    void calendarSyncIsOffByDefaultAndTheConnectionIsShown() throws Exception {
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.calendarSyncEnabled").value(false))
                .andExpect(jsonPath("$.calendarConfigured").value(true))
                .andExpect(jsonPath("$.calendarId").value("laura@example.com"))
                .andExpect(jsonPath("$.serviceAccountEmail").value("sync@miss-laura.iam.gserviceaccount.com"));

        calendar.configured = false;
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.calendarConfigured").value(false))
                .andExpect(jsonPath("$.serviceAccountEmail").doesNotExist());
    }

    @Test
    void theOwnerCanTurnCalendarSyncOnCheckItAndSyncExistingAppointments() throws Exception {
        mvc.perform(post("/api/owner/notifications/calendar/sync").with(Users.owner())).andExpect(status().isConflict());

        mvc.perform(put("/api/owner/notifications/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ownerEmail": null, "emailEnabled": true, "ownerCopyEnabled": true, "reminderEmailEnabled": true,
                                 "reminderHours": 24, "reminderSmsEnabled": false, "calendarSyncEnabled": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calendarSyncEnabled").value(true));

        mvc.perform(post("/api/owner/notifications/calendar/check").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Laura")));
        mvc.perform(post("/api/owner/notifications/calendar/sync").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.queued").value(0));

        calendar.configured = false;
        mvc.perform(post("/api/owner/notifications/calendar/check").with(Users.owner()))
                .andExpect(jsonPath("$.ok").value(false));
    }

    private static String businessJson(String phone) {
        return """
                {"businessName": "Miss Laura", "timeZone": "Europe/Warsaw", "slotIntervalMinutes": 15, "minNoticeMinutes": 120, "maxAdvanceDays": 60,
                 "bufferMinutes": 0, "cancellationNoticeHours": 24, "bookingIntro": "Hi", "contactPhone": %s, "instagramHandle": null}
                """.formatted(phone == null ? "null" : "\"" + phone + "\"");
    }
}
