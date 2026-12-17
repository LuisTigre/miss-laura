package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.TimeBlockService;
import com.tigtech.misslaura.scheduling.application.WeeklyHoursService;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.scheduling.infrastructure.StaffEntity;
import com.tigtech.misslaura.scheduling.infrastructure.StaffRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "Now" is Monday 2027-01-04 08:00 Warsaw; hours Mon-Wed 09:00-17:00; the service takes 2 hours. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
@Transactional
class OwnerAppointmentIT {

    private static final String MONDAY_10 = "2027-01-04T09:00:00Z";
    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";
    private static final String TUESDAY_13 = "2027-01-05T12:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    WeeklyHoursService weeklyHours;
    @Autowired
    TimeBlockService blocks;
    @Autowired
    StaffRepository staffRepository;
    @Autowired
    MutableClock clock;

    ServiceView braids;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        weeklyHours.replaceWeek(week);
    }

    private ResultActions createRaw(String startAt, String clientPart) throws Exception {
        return mvc.perform(post("/api/owner/appointments").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"serviceId\": \"%s\", \"startAt\": \"%s\", %s}".formatted(braids.id(), startAt, clientPart)));
    }

    private ResultActions create(String startAt, String name, String phone) throws Exception {
        return createRaw(startAt, "\"fullName\": \"%s\", \"phone\": %s".formatted(name, phone == null ? "null" : "\"" + phone + "\""));
    }

    private String createAndGetId(String startAt, String name, String phone) throws Exception {
        String body = create(startAt, name, phone).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void theOwnerCanBookAtShortNoticeForANewClient() throws Exception {
        // Monday 10:00 Warsaw is only two hours away: a public client could not book it, the owner can.
        create(MONDAY_10, "Walk-in Wanda", "+48 601 000 000")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.source").value("OWNER"))
                .andExpect(jsonPath("$.serviceName").value("Braids"))
                .andExpect(jsonPath("$.priceCents").value(30000))
                .andExpect(jsonPath("$.clientName").value("Walk-in Wanda"))
                .andExpect(jsonPath("$.clientPhone").value("+48601000000"))
                .andExpect(jsonPath("$.endAt").value("2027-01-04T11:00:00Z"));
    }

    @Test
    void thePriceCanBeOverriddenAndNotesAreKept() throws Exception {
        createRaw(MONDAY_10, "\"fullName\": \"Wanda\", \"priceCents\": 25000, \"notes\": \"Client note\", \"ownerNotes\": \"Bring hair\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceCents").value(25000))
                .andExpect(jsonPath("$.clientNotes").value("Client note"))
                .andExpect(jsonPath("$.ownerNotes").value("Bring hair"));
    }

    @Test
    void bookingStillRespectsHoursBlocksAndOtherAppointments() throws Exception {
        createAndGetId(TUESDAY_9, "Anna", "600100200");

        create("2027-01-05T09:00:00Z", "Beata", "600100300").andExpect(status().isConflict());
        create("2027-01-05T06:00:00Z", "Beata", "600100300").andExpect(status().isConflict());
        create("2027-01-07T08:00:00Z", "Beata", "600100300").andExpect(status().isConflict());
        blocks.create(Instant.parse("2027-01-05T11:00:00Z"), Instant.parse("2027-01-05T12:00:00Z"), "Lunch");
        create("2027-01-05T11:30:00Z", "Beata", "600100300").andExpect(status().isConflict());
        create(TUESDAY_13, "Beata", "600100300").andExpect(status().isCreated());
    }

    @Test
    void anExistingClientCanBeChosenById() throws Exception {
        String body = create(TUESDAY_9, "Anna", "600100200").andReturn().getResponse().getContentAsString();
        String clientId = body.replaceAll(".*\"clientId\":\"([^\"]+)\".*", "$1");

        createRaw(TUESDAY_13, "\"clientId\": \"" + clientId + "\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clientName").value("Anna"))
                .andExpect(jsonPath("$.clientId").value(clientId));
        createRaw("2027-01-06T08:00:00Z", "\"clientId\": \"00000000-0000-0000-0000-000000000000\"")
                .andExpect(status().isNotFound());
        createRaw("2027-01-06T08:00:00Z", "\"notes\": \"no client\"").andExpect(status().isBadRequest());
    }

    @Test
    void theCalendarListsAppointmentsForARangeWithAStatusFilter() throws Exception {
        String first = createAndGetId(TUESDAY_9, "Anna", "600100200");
        createAndGetId(TUESDAY_13, "Beata", "600100300");
        mvc.perform(post("/api/owner/appointments/" + first + "/cancel").with(Users.owner())).andExpect(status().isOk());

        mvc.perform(get("/api/owner/appointments?from=2027-01-05T00:00:00Z&to=2027-01-06T00:00:00Z").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].clientName").value("Anna"))
                .andExpect(jsonPath("$[1].clientName").value("Beata"));
        mvc.perform(get("/api/owner/appointments?from=2027-01-05T00:00:00Z&to=2027-01-06T00:00:00Z&status=CONFIRMED").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].clientName").value("Beata"));
        mvc.perform(get("/api/owner/appointments?from=2027-01-06T00:00:00Z&to=2027-01-07T00:00:00Z").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/owner/appointments?from=2027-01-06T00:00:00Z&to=2027-01-05T00:00:00Z").with(Users.owner()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/owner/appointments?from=2027-01-05T00:00:00Z&to=2027-01-06T00:00:00Z&status=NOPE").with(Users.owner()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anAppointmentCanBeReadAndMissingOnesAre404() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");

        mvc.perform(get("/api/owner/appointments/" + id).with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelToken").isNotEmpty());
        mvc.perform(get("/api/owner/appointments/00000000-0000-0000-0000-000000000000").with(Users.owner()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rescheduleMovesTheAppointmentAndKeepsItsLength() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");

        mvc.perform(post("/api/owner/appointments/" + id + "/reschedule").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"startAt\": \"" + TUESDAY_13 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startAt").value(TUESDAY_13))
                .andExpect(jsonPath("$.endAt").value("2027-01-05T14:00:00Z"));

        // The old time is free again.
        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-05&to=2027-01-05"))
                .andExpect(jsonPath("$.days['2027-01-05']", hasItem(TUESDAY_9)))
                .andExpect(jsonPath("$.days['2027-01-05']", not(hasItem(TUESDAY_13))));
    }

    @Test
    void anAppointmentMayMoveOverlappingItsOwnOldTime() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");

        mvc.perform(post("/api/owner/appointments/" + id + "/reschedule").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"startAt\": \"2027-01-05T08:30:00Z\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startAt").value("2027-01-05T08:30:00Z"));
    }

    @Test
    void rescheduleToATakenTimeIsAConflict() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");
        createAndGetId(TUESDAY_13, "Beata", "600100300");

        mvc.perform(post("/api/owner/appointments/" + id + "/reschedule").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"startAt\": \"" + TUESDAY_13 + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/owner/appointments/" + id).with(Users.owner()))
                .andExpect(jsonPath("$.startAt").value(TUESDAY_9));
    }

    @Test
    void cancellingFreesTheTimeAndACancelledAppointmentCannotBeChanged() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");

        mvc.perform(post("/api/owner/appointments/" + id + "/cancel").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty());
        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-05&to=2027-01-05"))
                .andExpect(jsonPath("$.days['2027-01-05']", hasItem(TUESDAY_9)));

        mvc.perform(post("/api/owner/appointments/" + id + "/reschedule").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"startAt\": \"" + TUESDAY_13 + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/owner/appointments/" + id + "/status").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"COMPLETED\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void appointmentsCanBeMarkedCompletedOrNoShowAndReopened() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");

        mvc.perform(post("/api/owner/appointments/" + id + "/status").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"NO_SHOW\"}"))
                .andExpect(jsonPath("$.status").value("NO_SHOW"));
        mvc.perform(post("/api/owner/appointments/" + id + "/status").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"COMPLETED\"}"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(post("/api/owner/appointments/" + id + "/status").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"CONFIRMED\"}"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(post("/api/owner/appointments/" + id + "/status").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"NOPE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reopeningIsRefusedWhenSomeoneElseTookTheTime() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");
        mvc.perform(post("/api/owner/appointments/" + id + "/status").with(Users.owner())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"NO_SHOW\"}")).andExpect(status().isOk());
        createAndGetId(TUESDAY_9, "Beata", "600100300");

        mvc.perform(post("/api/owner/appointments/" + id + "/status").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"CONFIRMED\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void ownerNotesCanBeEditedAndCleared() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");

        mvc.perform(patch("/api/owner/appointments/" + id + "/notes").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ownerNotes\": \"Prefers wash first\"}"))
                .andExpect(jsonPath("$.ownerNotes").value("Prefers wash first"));
        mvc.perform(patch("/api/owner/appointments/" + id + "/notes").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ownerNotes\": \" \"}"))
                .andExpect(jsonPath("$.ownerNotes").doesNotExist());
    }

    @Test
    void clientsAreSearchedViewedWithHistoryAndUpdated() throws Exception {
        String first = createAndGetId(TUESDAY_9, "Anna Kowalska", "+48 600 100 200");
        createAndGetId(TUESDAY_13, "Anna K.", "+48600100200");
        createAndGetId("2027-01-06T08:00:00Z", "Beata Nowak", "700100200");
        String clientId = mvc.perform(get("/api/owner/appointments/" + first).with(Users.owner()))
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"clientId\":\"([^\"]+)\".*", "$1");

        mvc.perform(get("/api/owner/clients").with(Users.owner())).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/owner/clients?q=kowal").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Anna Kowalska"));
        mvc.perform(get("/api/owner/clients?q=700100").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Beata Nowak"));

        mvc.perform(get("/api/owner/clients/" + clientId).with(Users.owner()))
                .andExpect(jsonPath("$.client.fullName").value("Anna Kowalska"))
                .andExpect(jsonPath("$.appointments", hasSize(2)))
                .andExpect(jsonPath("$.appointments[0].startAt").value(TUESDAY_13));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/owner/clients/" + clientId)
                        .with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\": \"Anna Kowalska-Nowak\", \"phone\": \"600100200\", \"email\": \"anna@example.com\", \"instagram\": \"@anna\", \"notes\": \"VIP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Anna Kowalska-Nowak"))
                .andExpect(jsonPath("$.notes").value("VIP"))
                .andExpect(jsonPath("$.instagram").value("@anna"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/owner/clients/" + clientId)
                        .with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\": \"Anna\", \"phone\": \"12\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/owner/clients/00000000-0000-0000-0000-000000000000").with(Users.owner()))
                .andExpect(status().isNotFound());
    }

    @Test
    void ownerAvailabilityIgnoresMinimumNoticeAndExcludesTheMovedAppointment() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "600100200");

        // Monday 10:00 Warsaw is two hours from "now": not for the public, but fine for the owner.
        mvc.perform(get("/api/owner/availability?durationMinutes=120&from=2027-01-04&to=2027-01-05").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days['2027-01-04']", hasItem(MONDAY_10)))
                .andExpect(jsonPath("$.days['2027-01-05']", not(hasItem(TUESDAY_9))));
        mvc.perform(get("/api/owner/availability?durationMinutes=120&from=2027-01-05&to=2027-01-05&excludeAppointmentId=" + id)
                        .with(Users.owner()))
                .andExpect(jsonPath("$.days['2027-01-05']", hasItem(TUESDAY_9)));
        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-04&to=2027-01-04"))
                .andExpect(jsonPath("$.days['2027-01-04']", not(hasItem(MONDAY_10))));
        mvc.perform(get("/api/owner/availability?durationMinutes=0&from=2027-01-04&to=2027-01-05").with(Users.owner()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/owner/availability?durationMinutes=60&from=2027-01-04&to=2027-01-05"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anAppointmentBelongsToTheDefaultStaffMemberAndTheCalendarShowsWho() throws Exception {
        String id = createAndGetId(TUESDAY_9, "Anna", "+48 600 100 200");
        String defaultStaffId = staffRepository.findAll().get(0).getId().toString();

        mvc.perform(get("/api/owner/appointments/" + id).with(Users.owner()))
                .andExpect(jsonPath("$.staffId").value(defaultStaffId))
                .andExpect(jsonPath("$.staffName").value("Miss Laura"));
        mvc.perform(get("/api/owner/appointments?from=2027-01-05T00:00:00Z&to=2027-01-06T00:00:00Z").with(Users.owner()))
                .andExpect(jsonPath("$[0].staffId").value(defaultStaffId))
                .andExpect(jsonPath("$[0].staffName").value("Miss Laura"));
    }

    @Test
    void eachStaffMemberHasTheirOwnHoursAndTheirOwnBookings() throws Exception {
        createAndGetId(TUESDAY_9, "Anna", "+48 600 100 200");
        StaffEntity ola = new StaffEntity();
        ola.setName("Ola");
        ola.setSortOrder(5);
        UUID olaId = staffRepository.saveAndFlush(ola).getId();
        weeklyHours.replaceWeek(olaId, List.of(new WeeklyRange(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))));

        // The default staff member is busy at 09:00 on Tuesday, Ola is not.
        create(TUESDAY_9, "Ewa", "+48 601 000 001").andExpect(status().isConflict());
        createRaw(TUESDAY_9, "\"fullName\": \"Ewa\", \"phone\": \"+48 601 000 001\", \"staffId\": \"%s\"".formatted(olaId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.staffId").value(olaId.toString()))
                .andExpect(jsonPath("$.staffName").value("Ola"));
        createRaw(TUESDAY_9, "\"fullName\": \"Eva\", \"phone\": \"+48 601 000 002\", \"staffId\": \"%s\"".formatted(olaId))
                .andExpect(status().isConflict());

        // Ola does not work on Monday, so nobody can book her then.
        createRaw(MONDAY_10, "\"fullName\": \"Ewa\", \"phone\": \"+48 601 000 001\", \"staffId\": \"%s\"".formatted(olaId))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/owner/availability?durationMinutes=120&from=2027-01-04&to=2027-01-04&staffId=" + olaId).with(Users.owner()))
                .andExpect(jsonPath("$.days['2027-01-04']").isEmpty());
        createRaw(TUESDAY_9, "\"fullName\": \"Ewa\", \"phone\": \"+48 601 000 001\", \"staffId\": \"%s\"".formatted(UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
