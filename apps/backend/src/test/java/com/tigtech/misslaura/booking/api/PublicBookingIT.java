package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.application.TimeBlockService;
import com.tigtech.misslaura.support.BookingFixture;
import com.tigtech.misslaura.scheduling.domain.BusinessSettings;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * "Now" is Monday 2027-01-04 08:00 Warsaw. Hours are Mon-Wed 09:00-17:00 and a braiding service takes 2 hours,
 * so Tuesday 09:00 Warsaw (08:00Z) is the first bookable time.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, BookingFixture.class})
@Transactional
class PublicBookingIT {

    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";
    private static final String TUESDAY_10 = "2027-01-05T09:00:00Z";
    private static final String TUESDAY_11 = "2027-01-05T10:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    TimeBlockService blocks;
    @Autowired
    BusinessSettingsService settings;
    @Autowired
    AppointmentRepository appointments;
    @Autowired
    ClientRepository clients;
    @Autowired
    MutableClock clock;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, "PLN", "#c2410c", true));
        catalog.create(new ServiceCommand("Retired", "retired", null, 60, 1000, "PLN", "#c2410c", false));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        fixture.openWeek(week);
    }

    private static String json(String slug, String startAt, String name, String phone, String email, String website) {
        return """
                {"linkSlug": %s, "startAt": %s, "fullName": %s, "phone": %s, "email": %s, "notes": "Shoulder length", "website": %s}
                """.formatted(q(slug), q(startAt), q(name), q(phone), q(email), q(website));
    }

    private static String q(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private ResultActions book(String startAt, String name, String phone, String email) throws Exception {
        return mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON)
                .content(json("braids", startAt, name, phone, email, null)));
    }

    private String bookAndGetToken(String startAt) throws Exception {
        String body = book(startAt, "Anna Kowalska", "+48 600 100 200", "anna@example.com")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"cancelToken\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void anAnonymousClientCanBookAndGetsAConfirmationWithACancelToken() throws Exception {
        book(TUESDAY_9, "Anna Kowalska", "+48 600 100 200", "anna@example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cancelToken").isNotEmpty())
                .andExpect(jsonPath("$.serviceName").value("Braids"))
                .andExpect(jsonPath("$.startAt").value(TUESDAY_9))
                .andExpect(jsonPath("$.endAt").value("2027-01-05T10:00:00Z"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.priceCents").value(30000))
                .andExpect(jsonPath("$.currency").value("PLN"))
                .andExpect(jsonPath("$.fullName").value("Anna Kowalska"))
                .andExpect(jsonPath("$.cancellable").value(true));

        assertThat(appointments.count()).isEqualTo(1);
        var saved = appointments.findAll().get(0);
        assertThat(saved.getPriceCents()).isEqualTo(30000);
        assertThat(saved.getServiceName()).isEqualTo("Braids");
        assertThat(saved.getClientNotes()).isEqualTo("Shoulder length");
        assertThat(saved.getCancelToken()).hasSizeGreaterThanOrEqualTo(32);
    }

    @Test
    void theBookedTimeAndTheOnesItOverlapsDisappearFromAvailability() throws Exception {
        book(TUESDAY_10, "Anna", "600100200", null).andExpect(status().isCreated());

        // 10:00-12:00 Warsaw is taken: 09:00 would end at 11:00, 12:00 is fine.
        mvc.perform(get("/api/public/availability?link=braids&from=2027-01-05&to=2027-01-05"))
                .andExpect(jsonPath("$.days['2027-01-05']", not(hasItem("2027-01-05T08:00:00Z"))))
                .andExpect(jsonPath("$.days['2027-01-05']", not(hasItem("2027-01-05T09:00:00Z"))))
                .andExpect(jsonPath("$.days['2027-01-05']", not(hasItem("2027-01-05T10:00:00Z"))))
                .andExpect(jsonPath("$.days['2027-01-05']", hasItem("2027-01-05T11:00:00Z")));
    }

    @Test
    void aTakenSlotIsRefusedWithConflictAndAReason() throws Exception {
        book(TUESDAY_10, "Anna", "600100200", null).andExpect(status().isCreated());

        book(TUESDAY_10, "Beata", "600100300", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(containsString("just taken")));
        book(TUESDAY_9.replace("08:00", "08:30"), "Celina", "600100400", null).andExpect(status().isConflict());
        book("2027-01-05T11:00:00Z", "Dorota", "600100500", null).andExpect(status().isCreated());
        assertThat(appointments.count()).isEqualTo(2);
    }

    @Test
    void aFilledHoneypotPretendsSuccessAndSavesNothing() throws Exception {
        mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON)
                        .content(json("braids", TUESDAY_9, "Spam Bot", "600100200", null, "http://spam.example")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cancelToken").isNotEmpty())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        assertThat(appointments.count()).isZero();
        assertThat(clients.count()).isZero();
        // The slot stays free for a real client.
        book(TUESDAY_9, "Anna", "600100200", null).andExpect(status().isCreated());
    }

    @Test
    void refusesTimesOutsideWorkingHoursTooSoonTooFarAheadOrBlocked() throws Exception {
        // 07:00 Warsaw Tuesday is before opening.
        book("2027-01-05T06:00:00Z", "Anna", "600100200", null).andExpect(status().isConflict());
        // Thursday has no hours.
        book("2027-01-07T08:00:00Z", "Anna", "600100200", null).andExpect(status().isConflict());
        // Monday 09:00 Warsaw is only 1 hour after "now" (12 hours of notice needed).
        book("2027-01-04T08:00:00Z", "Anna", "600100200", null).andExpect(status().isConflict());
        // Far ahead, beyond the 60 day limit (a Monday, 2027-03-08).
        fixture.openWeek(List.of(new WeeklyRange(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))));
        book("2027-03-08T08:00:00Z", "Anna", "600100200", null).andExpect(status().isConflict());
        book("2027-03-01T08:00:00Z", "Anna", "600100200", null).andExpect(status().isCreated());
        // Blocked time.
        blocks.create(Instant.parse("2027-01-11T07:00:00Z"), Instant.parse("2027-01-11T16:00:00Z"), "Holiday", null);
        book("2027-01-11T09:00:00Z", "Beata", "600100300", null).andExpect(status().isConflict());
        // Past.
        book("2026-12-01T08:00:00Z", "Anna", "600100200", null).andExpect(status().isConflict());
    }

    @Test
    void bufferBetweenAppointmentsIsEnforcedOnBooking() throws Exception {
        BusinessSettings current = settings.get();
        settings.update(new BusinessSettings(current.businessName(), current.timeZone(), 15, 720, 60, 30,
                24, null, null, null, current.showPrices(), current.serviceSelection(), current.defaultServiceId(),
                current.timeOnlyDurationMinutes()));
        book(TUESDAY_9, "Anna", "600100200", null).andExpect(status().isCreated());

        // 09:00-11:00 plus 30 minutes of buffer: 11:00 and 11:15 Warsaw are refused, 11:30 is fine.
        book("2027-01-05T10:00:00Z", "Beata", "600100300", null).andExpect(status().isConflict());
        book("2027-01-05T10:15:00Z", "Beata", "600100300", null).andExpect(status().isConflict());
        book("2027-01-05T10:30:00Z", "Beata", "600100300", null).andExpect(status().isCreated());
    }

    @Test
    void validatesNameAndContactDetails() throws Exception {
        book(TUESDAY_9, " ", "600100200", null).andExpect(status().isBadRequest());
        book(TUESDAY_9, "Anna", null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("phone number or an email")));
        book(TUESDAY_9, "Anna", "12", null).andExpect(status().isBadRequest());
        book(TUESDAY_9, "Anna", null, "not-an-email").andExpect(status().isBadRequest());
        book(null, "Anna", "600100200", null).andExpect(status().isBadRequest());
        mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON)
                        .content(json("nope", TUESDAY_9, "Anna", "600100200", null, null)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON)
                        .content(json("retired", TUESDAY_9, "Anna", "600100200", null, null)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
        assertThat(appointments.count()).isZero();
        // Either contact is enough.
        book(TUESDAY_9, "Anna", null, "anna@example.com").andExpect(status().isCreated());
    }

    @Test
    void aReturningClientIsMatchedByPhoneOrEmail() throws Exception {
        book(TUESDAY_9, "Anna Kowalska", "+48 600 100 200", "anna@example.com").andExpect(status().isCreated());
        book(TUESDAY_11, "Ania K.", "+48600100200", null).andExpect(status().isCreated());
        book("2027-01-05T12:00:00Z", "Anna K", null, "ANNA@example.com").andExpect(status().isCreated());
        book("2027-01-06T08:00:00Z", "Someone Else", "700100200", "other@example.com").andExpect(status().isCreated());

        assertThat(clients.count()).isEqualTo(2);
        assertThat(clients.findAll()).extracting("fullName").contains("Anna Kowalska", "Someone Else");
    }

    @Test
    void theClientCanSeeTheirBookingByToken() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);

        mvc.perform(get("/api/public/appointments/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceName").value("Braids"))
                .andExpect(jsonPath("$.startAt").value(TUESDAY_9))
                .andExpect(jsonPath("$.cancellable").value(true));
        mvc.perform(get("/api/public/appointments/unknown-token")).andExpect(status().isNotFound());
    }

    @Test
    void cancellingFreesTheSlotAndCannotBeDoneTwice() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);

        mvc.perform(post("/api/public/appointments/" + token + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellable").value(false));
        mvc.perform(post("/api/public/appointments/" + token + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("already cancelled")));
        mvc.perform(get("/api/public/availability?link=braids&from=2027-01-05&to=2027-01-05"))
                .andExpect(jsonPath("$.days['2027-01-05']", hasItem(TUESDAY_9)));
        book(TUESDAY_9, "Beata", "600100300", null).andExpect(status().isCreated());
    }

    @Test
    void cancellingIsRefusedInsideTheNoticeWindow() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);

        // Appointment is Tuesday 08:00Z; with 24 h notice the last moment is Monday 08:00Z.
        clock.set(Instant.parse("2027-01-04T09:00:00Z"));

        mvc.perform(get("/api/public/appointments/" + token))
                .andExpect(jsonPath("$.cancellable").value(false))
                .andExpect(jsonPath("$.cancellationMessage").value(containsString("24 hours")));
        mvc.perform(post("/api/public/appointments/" + token + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("24 hours")));
        assertThat(appointments.findAll().get(0).getStatus().name()).isEqualTo("CONFIRMED");

        clock.set(Instant.parse("2027-01-04T07:59:00Z"));
        mvc.perform(post("/api/public/appointments/" + token + "/cancel")).andExpect(status().isOk());
    }

    @Test
    void theBookingEndpointsNeedNoToken() throws Exception {
        mvc.perform(get("/api/public/appointments/whatever")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/appointments")).andExpect(status().is4xxClientError());
    }
}
