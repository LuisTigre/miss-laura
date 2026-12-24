package com.tigtech.misslaura.booking.api;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.booking.application.LoyaltyService;
import com.tigtech.misslaura.booking.domain.LoyaltyReason;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyLedgerEntity;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyLedgerRepository;
import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.GroupCommand;
import com.tigtech.misslaura.catalog.application.PersonalLinkCommand;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.notifications.application.NotificationDispatcher;
import com.tigtech.misslaura.notifications.application.NotificationSettingsService;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.notifications.application.RecordingEmailSender;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Part 4 end to end: earning, reversal, welcome and birthday points, expiry, rewards, the visibility rules and the
 * off-by-default guarantee. "Now" is Monday 2027-01-04 08:00 Warsaw; owner bookings may be placed at any free time.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class, BookingFixture.class})
@Transactional
class LoyaltyIT {

    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";
    private static final String TUESDAY_13 = "2027-01-05T12:00:00Z";
    private static final String WEDNESDAY_9 = "2027-01-06T08:00:00Z";
    private static final String WEDNESDAY_13 = "2027-01-06T12:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    ClientRepository clients;
    @Autowired
    LoyaltyService loyalty;
    @Autowired
    LoyaltyLedgerRepository ledger;
    @Autowired
    ClientGroupService groups;
    @Autowired
    BookingLinkService links;
    @Autowired
    NotificationDispatcher dispatcher;
    @Autowired
    NotificationSettingsService notificationSettings;
    @Autowired
    RecordingEmailSender sender;
    @Autowired
    MutableClock clock;

    private ServiceView braids;
    private ServiceView takedown;
    private ClientGroupView group;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        sender.reset();
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 240, 40000, "PLN", "#c2410c", true));
        takedown = catalog.create(new ServiceCommand("Takedown", "takedown", null, 60, 8000, "PLN", "#0f766e", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        group = fixture.openWeek(week);
        notificationSettings.update(new NotificationSettings("laura@example.com", true, true, true, 24));
    }

    // ---- helpers -------------------------------------------------------------------------------------------

    private ResultActions owner(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions owner(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(Users.owner()));
    }

    private String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    private UUID client(String name, String phone, String email) {
        ClientEntity c = new ClientEntity();
        c.setFullName(name);
        c.setPhone(phone);
        c.setEmail(email);
        c.setGroupId(group.id());
        return clients.save(c).getId();
    }

    private UUID book(UUID clientId, String startAt) throws Exception {
        String json = body(owner(post("/api/owner/appointments"), """
                {"groupId": "%s", "startAt": "%s", "clientId": "%s", "durationMinutes": 60}"""
                .formatted(group.id(), startAt, clientId)).andExpect(status().isCreated()));
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }

    private UUID bookWith(UUID clientId, String startAt, ServiceView service) throws Exception {
        UUID id = book(clientId, startAt);
        owner(post("/api/owner/appointments/" + id + "/services"), "{\"serviceId\": \"%s\"}".formatted(service.id())).andExpect(status().isOk());
        return id;
    }

    private ResultActions setStatus(UUID appointment, String status) throws Exception {
        return owner(post("/api/owner/appointments/" + appointment + "/status"), "{\"status\": \"%s\"}".formatted(status));
    }

    private void turnOn(String mode, String rate, int welcome, Integer birthday, Integer expireMonths) throws Exception {
        owner(put("/api/owner/loyalty/settings"), """
                {"enabled": true, "earnMode": "%s", "earnRate": %s, "welcomePoints": %d, "birthdayPoints": %s, "expireAfterMonths": %s}"""
                .formatted(mode, rate, welcome, birthday, expireMonths)).andExpect(status().isOk());
    }

    private UUID reward(String name, int cost, String type, String extra) throws Exception {
        String json = body(owner(post("/api/owner/loyalty/rewards"), """
                {"name": "%s", "pointsCost": %d, "type": "%s" %s}""".formatted(name, cost, type, extra)).andExpect(status().isCreated()));
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }

    private long balance(UUID clientId) throws Exception {
        String json = body(owner(get("/api/owner/clients/" + clientId + "/loyalty")).andExpect(status().isOk()));
        return ((Number) JsonPath.read(json, "$.balance")).longValue();
    }

    private List<LoyaltyLedgerEntity> lines(UUID clientId) {
        return ledger.findByClientIdOrderByIdAsc(clientId);
    }

    private int ledgerSum(UUID clientId) {
        return lines(clientId).stream().mapToInt(LoyaltyLedgerEntity::getPoints).sum();
    }

    // ---- off by default ------------------------------------------------------------------------------------

    @Test
    void theProgramIsOffByDefaultAndNothingIsWrittenOrShown() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        owner(get("/api/owner/loyalty")).andExpect(status().isOk()).andExpect(jsonPath("$.settings.enabled").value(false));

        UUID visit = bookWith(ama, TUESDAY_9, braids);
        setStatus(visit, "COMPLETED").andExpect(status().isOk());
        setStatus(visit, "NO_SHOW").andExpect(status().isOk());
        setStatus(visit, "COMPLETED").andExpect(status().isOk());

        assertThat(lines(ama)).isEmpty();
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 10, \"note\": \"gift\"}").andExpect(status().isConflict());
        owner(get("/api/owner/appointments/" + visit + "/loyalty")).andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false)).andExpect(jsonPath("$.canRedeem").value(false));
        assertThat(loyalty.expireDue()).isZero();
        assertThat(loyalty.awardBirthdays()).isZero();
        assertThat(lines(ama)).isEmpty();
        assertThat(loyalty.standingForClient(ama)).isEmpty();
    }

    @Test
    void whileOffAPersonalLinkAndTheEmailsMentionNoPoints() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        BookingLinkView personal = personalLink(ama);

        mvc.perform(get("/api/public/links/" + personal.slug())).andExpect(status().isOk()).andExpect(jsonPath("$.loyalty").value(nullValue()));
        publicBooking(personal.slug(), TUESDAY_9, "Ama Mensah", "+48 600 111 222", "ama@example.com", braids);
        dispatcher.dispatchDue();

        assertThat(sender.sent).isNotEmpty();
        assertThat(sender.sent).allSatisfy(m -> assertThat(m.text().toLowerCase()).doesNotContain("points"));
    }

    // ---- earning -------------------------------------------------------------------------------------------

    @Test
    void completingAnAppointmentEarnsPerVisitPointsNotBooking() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);

        UUID visit = bookWith(ama, TUESDAY_9, braids);
        assertThat(balance(ama)).isZero();
        setStatus(visit, "COMPLETED").andExpect(status().isOk());

        assertThat(balance(ama)).isEqualTo(10);
        assertThat(lines(ama)).singleElement().satisfies(l -> {
            assertThat(l.getReason()).isEqualTo(LoyaltyReason.EARNED);
            assertThat(l.getAppointmentId()).isEqualTo(visit);
            assertThat(l.getCreatedBy()).isEqualTo("system");
        });
        setStatus(visit, "COMPLETED").andExpect(status().isOk());
        assertThat(lines(ama)).hasSize(1);
    }

    @Test
    void perAmountEarnsOnTheTotalOfTheAppointment() throws Exception {
        turnOn("PER_AMOUNT", "0.5", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID visit = bookWith(ama, TUESDAY_9, braids);
        owner(post("/api/owner/appointments/" + visit + "/services"), "{\"serviceId\": \"%s\"}".formatted(takedown.id())).andExpect(status().isOk());

        setStatus(visit, "COMPLETED").andExpect(status().isOk());

        assertThat(balance(ama)).isEqualTo(240);
    }

    @Test
    void aGroupMultiplierScalesWhatItsClientsEarnAndAnOptOutEarnsNothing() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        owner(put("/api/owner/loyalty/groups/" + group.id()), "{\"optedOut\": false, \"multiplier\": 1.5}").andExpect(status().isOk())
                .andExpect(jsonPath("$.multiplier").value(1.5));
        UUID first = book(ama, TUESDAY_9);
        setStatus(first, "COMPLETED").andExpect(status().isOk());
        assertThat(balance(ama)).isEqualTo(15);

        owner(put("/api/owner/loyalty/groups/" + group.id()), "{\"optedOut\": true, \"multiplier\": 1}").andExpect(status().isOk());
        UUID second = book(ama, TUESDAY_13);
        setStatus(second, "COMPLETED").andExpect(status().isOk());
        assertThat(balance(ama)).isEqualTo(15);

        owner(get("/api/owner/loyalty")).andExpect(jsonPath("$.groups[0].optedOut").value(true));
    }

    @Test
    void aGroupCanUseItsOwnModeAndRateAndADuplicateKeepsTheTerms() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        owner(put("/api/owner/loyalty/groups/" + group.id()), "{\"optedOut\": false, \"multiplier\": 1, \"earnMode\": \"PER_AMOUNT\", \"earnRate\": 1}")
                .andExpect(status().isOk());
        UUID visit = bookWith(ama, TUESDAY_9, braids);
        setStatus(visit, "COMPLETED").andExpect(status().isOk());
        assertThat(balance(ama)).isEqualTo(400);

        ClientGroupView copy = groups.duplicate(group.id());
        owner(get("/api/owner/loyalty")).andExpect(status().isOk())
                .andExpect(jsonPath("$.groups[?(@.groupId == '%s')].earnMode".formatted(copy.id())).value("PER_AMOUNT"));
    }

    @Test
    void welcomePointsComeOnTheFirstCompletedVisitOnly() throws Exception {
        turnOn("PER_VISIT", "10", 25, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);

        UUID first = book(ama, TUESDAY_9);
        setStatus(first, "COMPLETED").andExpect(status().isOk());
        assertThat(balance(ama)).isEqualTo(35);

        UUID second = book(ama, TUESDAY_13);
        setStatus(second, "COMPLETED").andExpect(status().isOk());
        assertThat(balance(ama)).isEqualTo(45);
        assertThat(lines(ama)).filteredOn(l -> l.getReason() == LoyaltyReason.WELCOME).hasSize(1);
    }

    // ---- reversal ------------------------------------------------------------------------------------------

    @Test
    void goingBackFromCompletedOrToNoShowReversesThePointsAndCompletingAgainEarnsAgain() throws Exception {
        turnOn("PER_VISIT", "10", 25, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID visit = book(ama, TUESDAY_9);

        setStatus(visit, "COMPLETED").andExpect(status().isOk());
        assertThat(balance(ama)).isEqualTo(35);
        setStatus(visit, "CONFIRMED").andExpect(status().isOk());
        assertThat(balance(ama)).isZero();
        assertThat(lines(ama)).extracting(LoyaltyLedgerEntity::getReason)
                .containsExactly(LoyaltyReason.EARNED, LoyaltyReason.WELCOME, LoyaltyReason.REVERSED, LoyaltyReason.REVERSED);
        assertThat(lines(ama)).filteredOn(l -> l.getReason() == LoyaltyReason.REVERSED).allSatisfy(l -> assertThat(l.getReversesId()).isNotNull());

        setStatus(visit, "COMPLETED").andExpect(status().isOk());
        assertThat(balance(ama)).isEqualTo(35);
        setStatus(visit, "NO_SHOW").andExpect(status().isOk());
        assertThat(balance(ama)).isZero();
        assertThat(ledgerSum(ama)).isZero();
    }

    @Test
    void theBalanceAlwaysEqualsTheSumOfTheLedger() throws Exception {
        turnOn("PER_VISIT", "10", 5, 20, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID a = book(ama, TUESDAY_9);
        UUID b = book(ama, TUESDAY_13);
        setStatus(a, "COMPLETED");
        setStatus(b, "COMPLETED");
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 7, \"note\": \"thank you\"}").andExpect(status().isOk());
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": -3, \"note\": \"correction\"}").andExpect(status().isOk());
        setStatus(a, "NO_SHOW");

        assertThat(balance(ama)).isEqualTo(ledgerSum(ama)).isEqualTo(loyalty.balanceOf(ama)).isEqualTo(14);
    }

    // ---- manual adjustment ---------------------------------------------------------------------------------

    @Test
    void theOwnerCanAdjustPointsWithAReasonButNotBelowZero() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);

        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 40, \"note\": \"Referred a friend\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(40));
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": -41, \"note\": \"too much\"}").andExpect(status().isConflict());
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 0, \"note\": \"nothing\"}").andExpect(status().isBadRequest());
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 5, \"note\": \"\"}").andExpect(status().isBadRequest());
        assertThat(balance(ama)).isEqualTo(40);
        owner(get("/api/owner/clients/" + ama + "/loyalty")).andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].reason").value("MANUAL_ADJUSTMENT"))
                .andExpect(jsonPath("$.history[0].note").value("Referred a friend"))
                .andExpect(jsonPath("$.history[0].createdBy").value("laura@example.com"));
    }

    // ---- redeeming -----------------------------------------------------------------------------------------

    @Test
    void redeemingMoreThanTheBalanceIsRefusedAndChangesNothing() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID fifty = reward("50 PLN off", 100, "DISCOUNT_AMOUNT", ", \"value\": 5000");
        UUID visit = bookWith(ama, TUESDAY_9, braids);
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 99, \"note\": \"start\"}").andExpect(status().isOk());

        owner(post("/api/owner/appointments/" + visit + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(fifty)).andExpect(status().isConflict());

        assertThat(balance(ama)).isEqualTo(99);
        assertThat(lines(ama)).hasSize(1);
        owner(get("/api/owner/appointments/" + visit)).andExpect(jsonPath("$.totalCents").value(40000)).andExpect(jsonPath("$.loyalty").value(nullValue()));
    }

    @Test
    void aRewardTakesTheDiscountOffTheTotalAndUndoGivesThePointsBack() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID fifty = reward("50 PLN off", 100, "DISCOUNT_AMOUNT", ", \"value\": 5000");
        reward("Too dear", 500, "DISCOUNT_PERCENT", ", \"value\": 50");
        UUID visit = bookWith(ama, TUESDAY_9, braids);
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 130, \"note\": \"start\"}").andExpect(status().isOk());

        owner(get("/api/owner/appointments/" + visit + "/loyalty")).andExpect(status().isOk())
                .andExpect(jsonPath("$.canRedeem").value(true)).andExpect(jsonPath("$.balance").value(130))
                .andExpect(jsonPath("$.affordable", hasSize(1))).andExpect(jsonPath("$.affordable[0].name").value("50 PLN off"))
                .andExpect(jsonPath("$.nextReward.name").value("Too dear")).andExpect(jsonPath("$.nextReward.pointsToGo").value(370));

        owner(post("/api/owner/appointments/" + visit + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(fifty)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.totalCents").value(35000))
                .andExpect(jsonPath("$.appointment.loyalty.rewardName").value("50 PLN off"))
                .andExpect(jsonPath("$.appointment.loyalty.pointsSpent").value(100))
                .andExpect(jsonPath("$.appointment.loyalty.discountCents").value(5000));
        assertThat(balance(ama)).isEqualTo(30);
        assertThat(lines(ama)).last().satisfies(l -> {
            assertThat(l.getReason()).isEqualTo(LoyaltyReason.REDEEMED);
            assertThat(l.getPoints()).isEqualTo(-100);
            assertThat(l.getRewardId()).isEqualTo(fifty);
            assertThat(l.getAppointmentId()).isEqualTo(visit);
        });
        owner(post("/api/owner/appointments/" + visit + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(fifty)).andExpect(status().isConflict());

        owner(delete("/api/owner/appointments/" + visit + "/loyalty/redeem")).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.totalCents").value(40000))
                .andExpect(jsonPath("$.appointment.loyalty").value(nullValue()));
        assertThat(balance(ama)).isEqualTo(130);
        assertThat(lines(ama)).last().satisfies(l -> {
            assertThat(l.getReason()).isEqualTo(LoyaltyReason.REVERSED);
            assertThat(l.getPoints()).isEqualTo(100);
            assertThat(l.getReversesId()).isNotNull();
        });
        assertThat(ledgerSum(ama)).isEqualTo(130);
        owner(delete("/api/owner/appointments/" + visit + "/loyalty/redeem")).andExpect(status().isConflict());
    }

    @Test
    void aPercentRewardNeverTakesMoreThanTheTotalAndEarnsOnWhatWasPaid() throws Exception {
        turnOn("PER_AMOUNT", "1", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID half = reward("50 percent off", 10, "DISCOUNT_PERCENT", ", \"value\": 50");
        UUID visit = bookWith(ama, TUESDAY_9, braids);
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 10, \"note\": \"start\"}").andExpect(status().isOk());

        owner(post("/api/owner/appointments/" + visit + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(half)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.totalCents").value(20000));
        setStatus(visit, "COMPLETED").andExpect(status().isOk());

        assertThat(balance(ama)).isEqualTo(200);
    }

    @Test
    void aFreeServiceRewardAddsTheServiceAndTakesItsPriceOff() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID free = reward("Free takedown", 50, "FREE_SERVICE", ", \"serviceId\": \"%s\"".formatted(takedown.id()));
        UUID visit = bookWith(ama, TUESDAY_9, braids);
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 60, \"note\": \"start\"}").andExpect(status().isOk());

        owner(post("/api/owner/appointments/" + visit + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(free)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.servicesDone", hasSize(2)))
                .andExpect(jsonPath("$.appointment.loyalty.discountCents").value(8000))
                .andExpect(jsonPath("$.appointment.totalCents").value(40000));
        assertThat(balance(ama)).isEqualTo(10);
    }

    @Test
    void aRewardNeedsAConfirmedOrCompletedAppointmentAndAnActiveReward() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID fifty = reward("50 PLN off", 10, "DISCOUNT_AMOUNT", ", \"value\": 5000");
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 60, \"note\": \"start\"}").andExpect(status().isOk());
        UUID cancelled = book(ama, TUESDAY_9);
        setStatus(cancelled, "CANCELLED").andExpect(status().isOk());
        owner(post("/api/owner/appointments/" + cancelled + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(fifty)).andExpect(status().isConflict());

        UUID visit = book(ama, TUESDAY_13);
        owner(put("/api/owner/loyalty/rewards/" + fifty), "{\"name\": \"50 PLN off\", \"pointsCost\": 10, \"type\": \"DISCOUNT_AMOUNT\", \"value\": 5000, \"active\": false}")
                .andExpect(status().isOk());
        owner(post("/api/owner/appointments/" + visit + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(fifty)).andExpect(status().isConflict());
        assertThat(balance(ama)).isEqualTo(60);
    }

    @Test
    void cancellingOrNoShowGivesAUsedRewardBack() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID fifty = reward("50 PLN off", 40, "DISCOUNT_AMOUNT", ", \"value\": 5000");
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 40, \"note\": \"start\"}").andExpect(status().isOk());
        UUID visit = bookWith(ama, TUESDAY_9, braids);
        owner(post("/api/owner/appointments/" + visit + "/loyalty/redeem"), "{\"rewardId\": \"%s\"}".formatted(fifty)).andExpect(status().isOk());
        assertThat(balance(ama)).isZero();

        setStatus(visit, "CANCELLED").andExpect(status().isOk()).andExpect(jsonPath("$.loyalty").value(nullValue()));

        assertThat(balance(ama)).isEqualTo(40);
        assertThat(ledgerSum(ama)).isEqualTo(40);
    }

    @Test
    void rewardsAreValidatedAndNeverDeleted() throws Exception {
        owner(post("/api/owner/loyalty/rewards"), "{\"name\": \"x\", \"pointsCost\": 0, \"type\": \"DISCOUNT_AMOUNT\", \"value\": 100}").andExpect(status().isBadRequest());
        owner(post("/api/owner/loyalty/rewards"), "{\"name\": \"x\", \"pointsCost\": 5, \"type\": \"DISCOUNT_PERCENT\", \"value\": 101}").andExpect(status().isBadRequest());
        owner(post("/api/owner/loyalty/rewards"), "{\"name\": \"x\", \"pointsCost\": 5, \"type\": \"FREE_SERVICE\"}").andExpect(status().isBadRequest());
        owner(post("/api/owner/loyalty/rewards"), "{\"name\": \"x\", \"pointsCost\": 5, \"type\": \"FREE_SERVICE\", \"serviceId\": \"%s\"}".formatted(UUID.randomUUID()))
                .andExpect(status().isBadRequest());
        owner(delete("/api/owner/loyalty/rewards/" + UUID.randomUUID())).andExpect(status().is4xxClientError());
    }

    // ---- expiry --------------------------------------------------------------------------------------------

    @Test
    void oldPointsExpireInTheDailyJobAndRecentOnesStay() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, 6);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        clock.set(Instant.parse("2026-03-01T10:00:00Z"));
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 50, \"note\": \"old\"}").andExpect(status().isOk());
        clock.set(Instant.parse("2026-12-01T10:00:00Z"));
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 30, \"note\": \"recent\"}").andExpect(status().isOk());

        clock.set(Instant.parse("2027-01-04T03:30:00Z"));
        assertThat(loyalty.expireDue()).isEqualTo(1);
        assertThat(loyalty.expireDue()).isZero();

        assertThat(balance(ama)).isEqualTo(30);
        assertThat(lines(ama)).last().satisfies(l -> {
            assertThat(l.getReason()).isEqualTo(LoyaltyReason.EXPIRED);
            assertThat(l.getPoints()).isEqualTo(-50);
            assertThat(l.getCreatedBy()).isEqualTo("system");
        });
        assertThat(ledgerSum(ama)).isEqualTo(30);
    }

    @Test
    void pointsNeverExpireWhenNoLifeIsSet() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        clock.set(Instant.parse("2020-03-01T10:00:00Z"));
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 50, \"note\": \"old\"}").andExpect(status().isOk());
        clock.set(Instant.parse("2027-01-04T03:30:00Z"));

        assertThat(loyalty.expireDue()).isZero();
        assertThat(balance(ama)).isEqualTo(50);
    }

    // ---- birthday ------------------------------------------------------------------------------------------

    @Test
    void aBirthdayIsDayAndMonthOnlyAndGivesPointsOncePerYear() throws Exception {
        turnOn("PER_VISIT", "10", 0, 20, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        owner(put("/api/owner/clients/" + ama + "/birthday"), "{\"month\": 2, \"day\": 30}").andExpect(status().isBadRequest());
        owner(put("/api/owner/clients/" + ama + "/birthday"), "{\"month\": 1, \"day\": null}").andExpect(status().isBadRequest());
        owner(put("/api/owner/clients/" + ama + "/birthday"), "{\"month\": 1, \"day\": 5}").andExpect(status().isOk());
        owner(get("/api/owner/clients/" + ama)).andExpect(jsonPath("$.client.birthdayMonth").value(1)).andExpect(jsonPath("$.client.birthdayDay").value(5));

        assertThat(loyalty.awardBirthdays()).isZero();
        clock.set(Instant.parse("2027-01-05T03:30:00Z"));
        assertThat(loyalty.awardBirthdays()).isEqualTo(1);
        assertThat(loyalty.awardBirthdays()).isZero();
        clock.set(Instant.parse("2027-01-06T03:30:00Z"));
        assertThat(loyalty.awardBirthdays()).isZero();

        assertThat(balance(ama)).isEqualTo(20);
        assertThat(lines(ama)).singleElement().satisfies(l -> {
            assertThat(l.getReason()).isEqualTo(LoyaltyReason.BIRTHDAY);
            assertThat(l.getNote()).isEqualTo("Birthday 2027");
        });
        owner(put("/api/owner/clients/" + ama + "/birthday"), "{\"month\": null, \"day\": null}").andExpect(status().isOk());
        owner(get("/api/owner/clients/" + ama)).andExpect(jsonPath("$.client.birthdayMonth").value(nullValue()));
    }

    @Test
    void aBirthdayIsNeverOnAClientsPublicOrExportedData() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", null);
        owner(put("/api/owner/clients/" + ama + "/birthday"), "{\"month\": 1, \"day\": 5}").andExpect(status().isOk());

        String csv = body(owner(get("/api/owner/clients/export.csv")).andExpect(status().isOk()));
        assertThat(csv).doesNotContain("birthday").doesNotContain("01-05");
    }

    // ---- who sees points -----------------------------------------------------------------------------------

    private BookingLinkView personalLink(UUID clientId) {
        groups.update(group.id(), new GroupCommand(group.name(), group.slug(), group.color(), group.description(), group.priority(),
                group.active(), group.calendarId(), new RuleSet(null, null, null, null, null, ServiceSelection.CLIENT_CHOOSES, null, null)));
        return links.createPersonal(new PersonalLinkCommand(group.id(), clientId, "For Ama", null, 3, Set.of(), null, null));
    }

    private ResultActions publicBookingResult(String linkSlug, String startAt, String name, String phone, String email, ServiceView service) throws Exception {
        String serviceJson = service == null ? "" : ", \"serviceId\": \"" + service.id() + "\"";
        String emailJson = email == null ? "null" : "\"" + email + "\"";
        return mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                {"linkSlug": "%s", "startAt": "%s", "fullName": "%s", "phone": "%s", "email": %s %s}
                """.formatted(linkSlug, startAt, name, phone, emailJson, serviceJson)));
    }

    private void publicBooking(String linkSlug, String startAt, String name, String phone, String email, ServiceView service) throws Exception {
        publicBookingResult(linkSlug, startAt, name, phone, email, service).andExpect(status().isCreated());
    }

    private void withTenPointsShort() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        reward("50 PLN off", 150, "DISCOUNT_AMOUNT", ", \"value\": 5000");
    }

    @Test
    void aPersonalLinkShowsHerPointsAndNextRewardButAGroupLinkNeverDoes() throws Exception {
        withTenPointsShort();
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 120, \"note\": \"start\"}").andExpect(status().isOk());
        BookingLinkView personal = personalLink(ama);

        mvc.perform(get("/api/public/links/" + personal.slug())).andExpect(status().isOk())
                .andExpect(jsonPath("$.loyalty.points").value(120))
                .andExpect(jsonPath("$.loyalty.nextReward.name").value("50 PLN off"))
                .andExpect(jsonPath("$.loyalty.nextReward.pointsToGo").value(30));
        mvc.perform(get("/api/public/links/braids")).andExpect(status().isOk()).andExpect(jsonPath("$.loyalty").value(nullValue()));
        mvc.perform(get("/api/public/links/braids")).andExpect(status().isOk());
    }

    @Test
    void aGroupLinkResponseNeverCarriesPointsEvenWhenThePhoneMatchesAClient() throws Exception {
        withTenPointsShort();
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 120, \"note\": \"start\"}").andExpect(status().isOk());

        String confirmation = body(publicBookingResult("braids", TUESDAY_9, "Ama Mensah", "+48 600 111 222", null, null).andExpect(status().isCreated()));

        assertThat(confirmation.toLowerCase()).doesNotContain("point").doesNotContain("loyalty").doesNotContain("120");
        String token = JsonPath.read(confirmation, "$.cancelToken");
        String summary = body(mvc.perform(get("/api/public/appointments/" + token)).andExpect(status().isOk()));
        assertThat(summary.toLowerCase()).doesNotContain("point").doesNotContain("loyalty");
    }

    @Test
    void aPersonalLinkBookingsEmailsShowHerPointsWhenTheyAreSent() throws Exception {
        withTenPointsShort();
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 120, \"note\": \"start\"}").andExpect(status().isOk());
        BookingLinkView personal = personalLink(ama);

        publicBooking(personal.slug(), TUESDAY_9, "Ama Mensah", "+48 600 111 222", "ama@example.com", braids);
        dispatcher.dispatchDue();
        var confirmation = sender.sent.stream().filter(m -> m.to().equals("ama@example.com")).findFirst().orElseThrow();
        assertThat(confirmation.text()).contains("You have 120 points: 30 more for 50 PLN off.");
        assertThat(confirmation.html()).contains("30 more for 50 PLN off");
        var ownerCopy = sender.sent.stream().filter(m -> m.to().equals("laura@example.com")).findFirst().orElseThrow();
        assertThat(ownerCopy.text().toLowerCase()).doesNotContain("loyalty points");

        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 40, \"note\": \"more\"}").andExpect(status().isOk());
        sender.reset();
        clock.set(Instant.parse("2027-01-04T08:00:00Z"));
        dispatcher.dispatchDue();
        assertThat(sender.sent).singleElement().satisfies(m -> {
            assertThat(m.subject()).startsWith("Reminder:");
            assertThat(m.text()).contains("You have 160 points");
        });
    }

    @Test
    void aGroupLinkBookingByANewClientGetsNoPointsInItsEmail() throws Exception {
        withTenPointsShort();

        publicBooking("braids", TUESDAY_9, "Anna Kowalska", "+48 600 100 200", "anna@example.com", null);
        dispatcher.dispatchDue();

        assertThat(sender.sent).isNotEmpty();
        assertThat(sender.sent).allSatisfy(m -> assertThat(m.text().toLowerCase()).doesNotContain("points"));
    }

    @Test
    void aGroupLinkBookingMatchingAClientWithAnEmailOnRecordMailsHerOwnAddressWithHerPoints() throws Exception {
        withTenPointsShort();
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 120, \"note\": \"start\"}").andExpect(status().isOk());

        publicBooking("braids", TUESDAY_9, "Someone Else", "+48 600 111 222", "typed-by-someone@example.com", null);
        dispatcher.dispatchDue();

        assertThat(sender.sent).extracting(m -> m.to()).doesNotContain("typed-by-someone@example.com");
        var hers = sender.sent.stream().filter(m -> m.to().equals("ama@example.com")).findFirst().orElseThrow();
        assertThat(hers.text()).contains("You have 120 points");
    }

    @Test
    void aGroupLinkBookingThatMatchesByPhoneCannotSendHerPointsToAnEmailItTyped() throws Exception {
        withTenPointsShort();
        UUID ama = client("Ama Mensah", "+48600111222", null);
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 120, \"note\": \"start\"}").andExpect(status().isOk());

        publicBooking("braids", TUESDAY_9, "Someone Else", "+48 600 111 222", "typed-by-someone@example.com", null);
        dispatcher.dispatchDue();

        assertThat(sender.sent).isNotEmpty();
        assertThat(sender.sent).allSatisfy(m -> assertThat(m.text().toLowerCase()).doesNotContain("points").doesNotContain("120"));
    }

    @Test
    void anOwnersBookingEmailShowsTheClientsOwnPoints() throws Exception {
        withTenPointsShort();
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 20, \"note\": \"start\"}").andExpect(status().isOk());

        book(ama, TUESDAY_9);
        dispatcher.dispatchDue();

        assertThat(sender.sent.stream().filter(m -> m.to().equals("ama@example.com")).findFirst().orElseThrow().text())
                .contains("You have 20 points: 130 more for 50 PLN off.");
    }

    @Test
    void anOptedOutClientWithNoPointsIsToldNothing() throws Exception {
        withTenPointsShort();
        owner(put("/api/owner/loyalty/groups/" + group.id()), "{\"optedOut\": true, \"multiplier\": 1}").andExpect(status().isOk());
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        BookingLinkView personal = personalLink(ama);

        mvc.perform(get("/api/public/links/" + personal.slug())).andExpect(status().isOk()).andExpect(jsonPath("$.loyalty").value(nullValue()));
    }

    // ---- the Clients page ----------------------------------------------------------------------------------

    @Test
    void theClientsPageShowsPointsAndFiltersByThem() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID kofi = client("Kofi Boateng", "+48600333444", null);
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 120, \"note\": \"start\"}").andExpect(status().isOk());
        owner(post("/api/owner/clients/" + kofi + "/loyalty/adjust"), "{\"points\": 20, \"note\": \"start\"}").andExpect(status().isOk());

        owner(get("/api/owner/clients/directory")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.fullName == 'Ama Mensah')].points").value(120));
        owner(get("/api/owner/clients/directory?minPoints=100")).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].fullName").value("Ama Mensah"));
        owner(get("/api/owner/clients/directory?maxPoints=50")).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].fullName").value("Kofi Boateng"));
        owner(post("/api/owner/segments/preview"), "{\"minPoints\": 100}").andExpect(status().isOk());
    }

    @Test
    void theLoyaltyTabListsBalancesAndRecentActivity() throws Exception {
        turnOn("PER_VISIT", "10", 0, null, null);
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID visit = book(ama, TUESDAY_9);
        setStatus(visit, "COMPLETED").andExpect(status().isOk());
        owner(post("/api/owner/clients/" + ama + "/loyalty/adjust"), "{\"points\": 5, \"note\": \"thanks\"}").andExpect(status().isOk());

        owner(get("/api/owner/loyalty/overview")).andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.clientsWithPoints").value(1))
                .andExpect(jsonPath("$.pointsOutstanding").value(15))
                .andExpect(jsonPath("$.top[0].clientName").value("Ama Mensah"))
                .andExpect(jsonPath("$.top[0].balance").value(15))
                .andExpect(jsonPath("$.recent", hasSize(2)))
                .andExpect(jsonPath("$.recent[0].reason").value("MANUAL_ADJUSTMENT"));
    }

    @Test
    void onlyTheOwnerReachesTheLoyaltyApi() throws Exception {
        mvc.perform(get("/api/owner/loyalty")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/owner/loyalty").with(Users.customer())).andExpect(status().isForbidden());
        mvc.perform(put("/api/owner/loyalty/settings").with(Users.customer()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\": true, \"earnMode\": \"PER_VISIT\", \"earnRate\": 1, \"welcomePoints\": 0}")).andExpect(status().isForbidden());
    }
}
