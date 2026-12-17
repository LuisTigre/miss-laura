package com.tigtech.misslaura.notifications.application;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationStatus;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.support.BookingFixture;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A reminder queued at booking must tell the client what she pays after a reward used later.
 * "Now" is Monday 2027-01-04 08:00 Warsaw. The visit is Wednesday 09:00, so the 24-hour reminder is still pending.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class, BookingFixture.class})
@Transactional
class LoyaltyReminderIT {

    private static final String WEDNESDAY_9 = "2027-01-06T08:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    ClientRepository clients;
    @Autowired
    NotificationRepository notifications;
    @Autowired
    NotificationSettingsService notificationSettings;
    @Autowired
    NotificationDispatcher dispatcher;
    @Autowired
    RecordingEmailSender sender;
    @Autowired
    MutableClock clock;

    private ServiceView braids;
    private ClientGroupView group;

    @BeforeEach
    void data() throws Exception {
        clock.set(TestClockConfig.DEFAULT_NOW);
        sender.reset();
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 240, 40000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        group = fixture.openWeek(week);
        notificationSettings.update(new NotificationSettings("laura@example.com", true, true, true, 24));
        owner(put("/api/owner/loyalty/settings"), """
                {"enabled": true, "earnMode": "PER_VISIT", "earnRate": 10, "welcomePoints": 0}""").andExpect(status().isOk());
    }

    private ResultActions owner(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void aReminderSentAfterARewardQuotesTheDiscountedTotal() throws Exception {
        ClientEntity client = new ClientEntity();
        client.setFullName("Ama Mensah");
        client.setPhone("+48600111222");
        client.setEmail("ama@example.com");
        client.setGroupId(group.id());
        UUID clientId = clients.save(client).getId();

        String booked = owner(post("/api/owner/appointments"), """
                {"groupId": "%s", "startAt": "%s", "clientId": "%s", "serviceId": "%s"}"""
                .formatted(group.id(), WEDNESDAY_9, clientId, braids.id())).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID appointmentId = UUID.fromString(JsonPath.read(booked, "$.id"));

        NotificationEntity reminder = notifications.findAll().stream()
                .filter(n -> n.getKind() == NotificationKind.CLIENT_REMINDER)
                .findFirst().orElseThrow();
        assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(reminder.getPriceCents()).isEqualTo(40000);

        owner(post("/api/owner/clients/" + clientId + "/loyalty/adjust"), "{\"points\": 100, \"note\": \"start\"}")
                .andExpect(status().isOk());
        String reward = owner(post("/api/owner/loyalty/rewards"), """
                {"name": "50 PLN off", "pointsCost": 100, "type": "DISCOUNT_AMOUNT", "value": 5000}""")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID rewardId = UUID.fromString(JsonPath.read(reward, "$.id"));
        owner(post("/api/owner/appointments/" + appointmentId + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(rewardId))
                .andExpect(status().isOk());

        dispatcher.dispatchDue();
        sender.reset();
        clock.set(Instant.parse("2027-01-05T08:00:00Z"));
        assertThat(dispatcher.dispatchDue()).isEqualTo(1);

        assertThat(sender.sent).singleElement().satisfies(mail -> {
            assertThat(mail.to()).isEqualTo("ama@example.com");
            assertThat(mail.subject()).startsWith("Reminder:");
            assertThat(mail.text()).contains("350 zł").contains("50 PLN off");
        });
    }
}
