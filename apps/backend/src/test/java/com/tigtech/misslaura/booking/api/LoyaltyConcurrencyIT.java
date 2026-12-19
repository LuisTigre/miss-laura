package com.tigtech.misslaura.booking.api;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.booking.application.LoyaltyService;
import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyLedgerEntity;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyLedgerRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.support.BookingFixture;
import com.tigtech.misslaura.support.MutableClock;
import com.tigtech.misslaura.support.TestClockConfig;
import com.tigtech.misslaura.support.Users;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Real transactions on several threads: simultaneous redemptions of one client must never spend more than the balance.
 * Nothing here is rolled back, so the schema is emptied after every round (every other test rolls back, so it is empty).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class, BookingFixture.class})
class LoyaltyConcurrencyIT {

    private static final String[] TIMES = {"2027-01-05T08:00:00Z", "2027-01-05T09:00:00Z", "2027-01-05T10:00:00Z", "2027-01-05T11:00:00Z"};
    private static final int ATTEMPTS = 4;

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
    MutableClock clock;
    @Autowired
    JdbcTemplate jdbc;

    private ServiceView braids;
    private ClientGroupView group;
    private UUID rewardId;

    @BeforeEach
    void data() throws Exception {
        clock.set(TestClockConfig.DEFAULT_NOW);
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 60, 40000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        group = fixture.openWeek(week);
        send(put("/api/owner/loyalty/settings"), """
                {"enabled": true, "earnMode": "PER_VISIT", "earnRate": 10, "welcomePoints": 0}""");
        String reward = send(post("/api/owner/loyalty/rewards"), """
                {"name": "50 PLN off", "pointsCost": 100, "type": "DISCOUNT_AMOUNT", "value": 5000}""");
        rewardId = UUID.fromString(JsonPath.read(reward, "$.id"));
    }

    @AfterEach
    void empty() {
        jdbc.execute("SET REFERENTIAL_INTEGRITY FALSE");
        List<String> tables = jdbc.queryForList("""
                SELECT table_schema || '.' || table_name FROM information_schema.tables
                WHERE table_type = 'BASE TABLE' AND table_schema = 'BOOKING' AND table_name NOT LIKE 'TENANT%'""", String.class);
        tables.forEach(t -> jdbc.execute("DELETE FROM " + t));
        jdbc.execute("SET REFERENTIAL_INTEGRITY TRUE");
    }

    private String send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
    }

    private UUID clientWith(int points) throws Exception {
        ClientEntity c = new ClientEntity();
        c.setFullName("Ama Mensah");
        c.setPhone("+48600111222");
        c.setGroupId(group.id());
        UUID id = clients.save(c).getId();
        loyalty.adjust(id, points, "start", "test");
        return id;
    }

    private UUID appointment(UUID clientId, String startAt) throws Exception {
        String json = send(post("/api/owner/appointments"), """
                {"groupId": "%s", "startAt": "%s", "clientId": "%s", "durationMinutes": 60}""".formatted(group.id(), startAt, clientId));
        UUID id = UUID.fromString(JsonPath.read(json, "$.id"));
        send(post("/api/owner/appointments/" + id + "/services"), "{\"serviceId\": \"%s\"}".formatted(braids.id()));
        return id;
    }

    private List<Integer> redeemAtOnce(List<UUID> appointments) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(appointments.size());
        CyclicBarrier start = new CyclicBarrier(appointments.size());
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (UUID appointment : appointments) {
                Callable<Integer> call = () -> {
                    start.await(10, TimeUnit.SECONDS);
                    return mvc.perform(post("/api/owner/appointments/" + appointment + "/loyalty/redeem").with(Users.owner())
                                    .contentType(MediaType.APPLICATION_JSON).content("{\"rewardId\": \"%s\"}".formatted(rewardId)))
                            .andReturn().getResponse().getStatus();
                };
                results.add(pool.submit(call));
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : results) {
                statuses.add(f.get(60, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }

    private void assertLedgerConsistent(UUID clientId, long expectedBalance) {
        List<LoyaltyLedgerEntity> lines = ledger.findByClientIdOrderByIdAsc(clientId);
        long sum = lines.stream().mapToLong(LoyaltyLedgerEntity::getPoints).sum();
        assertThat(sum).isEqualTo(expectedBalance).isEqualTo(loyalty.balanceOf(clientId)).isGreaterThanOrEqualTo(0);
        long running = 0;
        for (LoyaltyLedgerEntity line : lines) {
            running += line.getPoints();
            assertThat(running).as("running balance after entry %s", line.getId()).isGreaterThanOrEqualTo(0);
        }
    }

    @Test
    void whenThePointsCoverOneRewardExactlyOneOfSimultaneousRedemptionsWins() throws Exception {
        for (int round = 0; round < 5; round++) {
            UUID ama = clientWith(100);
            List<UUID> appointments = new ArrayList<>();
            for (int i = 0; i < ATTEMPTS; i++) {
                appointments.add(appointment(ama, TIMES[i]));
            }

            List<Integer> statuses = redeemAtOnce(appointments);

            assertThat(statuses).as("round %d", round).containsOnly(200, 409);
            assertThat(statuses.stream().filter(s -> s == 200).count()).as("round %d", round).isEqualTo(1);
            assertLedgerConsistent(ama, 0);
            assertThat(ledger.findByClientIdOrderByIdAsc(ama).stream().filter(l -> l.getPoints() < 0)).hasSize(1);
            empty();
            data();
        }
    }

    @Test
    void whenThePointsCoverTwoRewardsExactlyTwoWin() throws Exception {
        for (int round = 0; round < 3; round++) {
            UUID ama = clientWith(250);
            List<UUID> appointments = new ArrayList<>();
            for (int i = 0; i < ATTEMPTS; i++) {
                appointments.add(appointment(ama, TIMES[i]));
            }

            List<Integer> statuses = redeemAtOnce(appointments);

            assertThat(statuses.stream().filter(s -> s == 200).count()).as("round %d", round).isEqualTo(2);
            assertThat(statuses.stream().filter(s -> s == 409).count()).as("round %d", round).isEqualTo(2);
            assertLedgerConsistent(ama, 50);
            empty();
            data();
        }
    }

    @Test
    void simultaneousAdjustmentsAndRedemptionsNeverTakeTheBalanceBelowZero() throws Exception {
        UUID ama = clientWith(100);
        UUID appointment = appointment(ama, TIMES[0]);
        ExecutorService pool = Executors.newFixedThreadPool(3);
        CyclicBarrier start = new CyclicBarrier(3);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            results.add(pool.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return mvc.perform(post("/api/owner/appointments/" + appointment + "/loyalty/redeem").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rewardId\": \"%s\"}".formatted(rewardId))).andReturn().getResponse().getStatus();
            }));
            for (int i = 0; i < 2; i++) {
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return mvc.perform(post("/api/owner/clients/" + ama + "/loyalty/adjust").with(Users.owner())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"points\": -100, \"note\": \"correction\"}")).andReturn().getResponse().getStatus();
                }));
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : results) {
                statuses.add(f.get(60, TimeUnit.SECONDS));
            }

            assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1);
            assertLedgerConsistent(ama, 0);
        } finally {
            pool.shutdownNow();
        }
        mvc.perform(get("/api/owner/clients/" + ama + "/loyalty").with(Users.owner()));
    }
}
