package com.tigtech.misslaura.booking.api;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.booking.application.LoyaltyService;
import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.booking.domain.LoyaltyReason;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyLedgerEntity;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyLedgerRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The daily jobs as production runs them: through {@link LoyaltyService#runDailyJobs()}, the method the scheduler calls,
 * with no test transaction around it. Nothing is rolled back, so the booking schema is emptied afterwards.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class, BookingFixture.class})
class LoyaltyDailyJobsIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    LoyaltyService loyalty;
    @Autowired
    LoyaltyLedgerRepository ledger;
    @Autowired
    MutableClock clock;
    @Autowired
    JdbcTemplate jdbc;

    @MockitoSpyBean
    ClientRepository clients;

    private ClientGroupView group;

    @BeforeEach
    void data() throws Exception {
        clock.set(TestClockConfig.DEFAULT_NOW);
        catalog.create(new ServiceCommand("Braids", "braids", null, 60, 40000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        group = fixture.openWeek(week);
    }

    @AfterEach
    void empty() {
        reset(clients);
        jdbc.execute("SET REFERENTIAL_INTEGRITY FALSE");
        List<String> tables = jdbc.queryForList("""
                SELECT table_schema || '.' || table_name FROM information_schema.tables
                WHERE table_type = 'BASE TABLE' AND table_schema = 'BOOKING' AND table_name NOT LIKE 'TENANT%'""", String.class);
        tables.forEach(t -> jdbc.execute("DELETE FROM " + t));
        jdbc.execute("SET REFERENTIAL_INTEGRITY TRUE");
        clock.set(TestClockConfig.DEFAULT_NOW);
    }

    private String send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String body) throws Exception {
        var result = mvc.perform(request.with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        assertThat(result.getResponse().getStatus()).isLessThan(300);
        return result.getResponse().getContentAsString();
    }

    private void turnOn(Integer expireMonths, Integer birthdayPoints) throws Exception {
        send(put("/api/owner/loyalty/settings"), """
                {"enabled": true, "earnMode": "PER_VISIT", "earnRate": 10, "welcomePoints": 0, "birthdayPoints": %s, "expireAfterMonths": %s}"""
                .formatted(birthdayPoints, expireMonths));
    }

    private UUID client(String name, String phone) {
        ClientEntity c = new ClientEntity();
        c.setFullName(name);
        c.setPhone(phone);
        c.setGroupId(group.id());
        return clients.save(c).getId();
    }

    private void adjust(UUID clientId, int points) throws Exception {
        send(post("/api/owner/clients/" + clientId + "/loyalty/adjust"), "{\"points\": %d, \"note\": \"start\"}".formatted(points));
    }

    private void birthday(UUID clientId, int month, int day) throws Exception {
        send(put("/api/owner/clients/" + clientId + "/birthday"), "{\"month\": %d, \"day\": %d}".formatted(month, day));
    }

    private List<LoyaltyLedgerEntity> lines(UUID clientId) {
        return ledger.findByClientIdOrderByIdAsc(clientId);
    }

    private long count(UUID clientId, LoyaltyReason reason) {
        return lines(clientId).stream().filter(l -> l.getReason() == reason).count();
    }

    @Test
    void theDailyRunExpiresOldPointsAndGivesBirthdayPointsAndASecondRunWritesNothing() throws Exception {
        turnOn(6, 20);
        UUID ama = client("Ama Mensah", "+48600111222");
        UUID kofi = client("Kofi Boateng", "+48600333444");
        clock.set(Instant.parse("2026-03-01T10:00:00Z"));
        adjust(ama, 50);
        clock.set(Instant.parse("2026-12-01T10:00:00Z"));
        adjust(ama, 30);
        adjust(kofi, 40);
        birthday(ama, 1, 5);
        birthday(kofi, 6, 1);

        clock.set(Instant.parse("2027-01-05T02:30:00Z"));
        loyalty.runDailyJobs();

        assertThat(count(ama, LoyaltyReason.EXPIRED)).isEqualTo(1);
        assertThat(lines(ama)).filteredOn(l -> l.getReason() == LoyaltyReason.EXPIRED).singleElement()
                .satisfies(l -> assertThat(l.getPoints()).isEqualTo(-50));
        assertThat(count(ama, LoyaltyReason.BIRTHDAY)).isEqualTo(1);
        assertThat(lines(ama)).filteredOn(l -> l.getReason() == LoyaltyReason.BIRTHDAY).singleElement()
                .satisfies(l -> assertThat(l.getNote()).isEqualTo("Birthday 2027"));
        assertThat(ledger.balanceOf(ama)).isEqualTo(50);
        assertThat(count(kofi, LoyaltyReason.EXPIRED)).isZero();
        assertThat(count(kofi, LoyaltyReason.BIRTHDAY)).isZero();
        assertThat(ledger.balanceOf(kofi)).isEqualTo(40);

        int amaLines = lines(ama).size();
        int kofiLines = lines(kofi).size();
        loyalty.runDailyJobs();
        assertThat(lines(ama)).hasSize(amaLines);
        assertThat(lines(kofi)).hasSize(kofiLines);
        assertThat(ledger.balanceOf(ama)).isEqualTo(50);
    }

    @Test
    void oneClientFailingDoesNotStopTheOthersFromExpiringOrReceivingBirthdayPoints() throws Exception {
        turnOn(6, 20);
        UUID broken = client("Broken Client", "+48600111001");
        UUID ama = client("Ama Mensah", "+48600111222");
        UUID kofi = client("Kofi Boateng", "+48600333444");
        clock.set(Instant.parse("2026-03-01T10:00:00Z"));
        adjust(broken, 15);
        adjust(ama, 25);
        adjust(kofi, 35);
        birthday(broken, 1, 5);
        birthday(ama, 1, 5);
        birthday(kofi, 1, 5);

        doThrow(new IllegalStateException("lock failed")).when(clients).lockById(broken);

        clock.set(Instant.parse("2027-01-05T02:30:00Z"));
        loyalty.runDailyJobs();

        assertThat(count(broken, LoyaltyReason.EXPIRED)).isZero();
        assertThat(count(broken, LoyaltyReason.BIRTHDAY)).isZero();
        assertThat(count(ama, LoyaltyReason.EXPIRED)).isEqualTo(1);
        assertThat(count(ama, LoyaltyReason.BIRTHDAY)).isEqualTo(1);
        assertThat(count(kofi, LoyaltyReason.EXPIRED)).isEqualTo(1);
        assertThat(count(kofi, LoyaltyReason.BIRTHDAY)).isEqualTo(1);
        assertThat(ledger.balanceOf(ama)).isEqualTo(20);
        assertThat(ledger.balanceOf(kofi)).isEqualTo(20);
    }

    @Test
    void savingABirthdayReturnsTheStoredDayAndMonth() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222");
        String saved = send(put("/api/owner/clients/" + ama + "/birthday"), "{\"month\": 3, \"day\": 5}");
        assertThat((Integer) JsonPath.read(saved, "$.birthdayMonth")).isEqualTo(3);
        assertThat((Integer) JsonPath.read(saved, "$.birthdayDay")).isEqualTo(5);
        String cleared = send(put("/api/owner/clients/" + ama + "/birthday"), "{\"month\": null, \"day\": null}");
        assertThat((Object) JsonPath.read(cleared, "$.birthdayMonth")).isNull();
        assertThat((Object) JsonPath.read(cleared, "$.birthdayDay")).isNull();
    }
}
