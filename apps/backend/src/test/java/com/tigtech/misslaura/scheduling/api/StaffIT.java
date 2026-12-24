package com.tigtech.misslaura.scheduling.api;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.catalog.infrastructure.BookingLinkRepository;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.support.BookingFixture;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Staff members: one client per free staff member at a time, picked per flow. "Now" is Monday 2027-01-04 08:00 Warsaw. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, BookingFixture.class})
@Transactional
class StaffIT {

    /** Tuesday 09:00 in Warsaw. */
    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    BookingLinkRepository linkRepository;

    ServiceView braids;
    ServiceView nails;

    @BeforeEach
    void data() {
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, "PLN", "#c2410c", true));
        nails = catalog.create(new ServiceCommand("Nails", "nails", null, 60, 10000, "PLN", "#7c3aed", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        fixture.openWeek(week);
    }

    private String addStaff(String name, String services, String hours) throws Exception {
        String body = mvc.perform(post("/api/owner/staff").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "%s", "color": "#2563eb", "active": true, "sortOrder": 0, %s, "hours": %s}"""
                        .formatted(name, services, hours)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String addStaff(String name) throws Exception {
        return addStaff(name, "\"allServices\": true", "[]");
    }

    private ResultActions book(String slug, String phone, String extra) throws Exception {
        return mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                {"linkSlug": "%s", "startAt": "%s", "fullName": "Client %s", "phone": "%s"%s}
                """.formatted(slug, TUESDAY_9, phone, phone, extra)));
    }

    private void staffRule(String slug, String body) throws Exception {
        String linkId = linkRepository.findBySlug(slug).orElseThrow().getId().toString();
        mvc.perform(put("/api/owner/booking-links/" + linkId + "/staff-rule").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    @Test
    void twoStaffMembersTakeTwoClientsAtTheSameTime() throws Exception {
        addStaff("Ana");
        addStaff("Bia");

        book("braids", "+48600100201", "").andExpect(status().isCreated()).andExpect(jsonPath("$.staffName").value("Ana"));
        // Ana is busy, Bia is not: the time is still offered, and goes to Bia.
        mvc.perform(get("/api/public/availability?link=braids&from=2027-01-05&to=2027-01-05"))
                .andExpect(jsonPath("$.days['2027-01-05']", hasItem(TUESDAY_9)));
        book("braids", "+48600100202", "").andExpect(status().isCreated()).andExpect(jsonPath("$.staffName").value("Bia"));
        // Nobody is left.
        mvc.perform(get("/api/public/availability?link=braids&from=2027-01-05&to=2027-01-05"))
                .andExpect(jsonPath("$.days['2027-01-05']", not(hasItem(TUESDAY_9))));
        book("braids", "+48600100203", "").andExpect(status().isConflict());
    }

    @Test
    void onlyStaffWhoDoTheServiceAndWorkThenCount() throws Exception {
        addStaff("Ana");
        addStaff("Bia", "\"allServices\": false, \"serviceIds\": [\"%s\"]".formatted(nails.id()), "[]");
        addStaff("Cleo", "\"allServices\": true", "[{\"dayOfWeek\": 3, \"startTime\": \"09:00\", \"endTime\": \"17:00\"}]");

        // Bia does not do braids and Cleo only works on Wednesday: Ana alone on Tuesday.
        book("braids", "+48600100211", "").andExpect(status().isCreated()).andExpect(jsonPath("$.staffName").value("Ana"));
        book("braids", "+48600100212", "").andExpect(status().isConflict());
        // Nails: Bia is free.
        book("nails", "+48600100213", "").andExpect(status().isCreated()).andExpect(jsonPath("$.staffName").value("Bia"));
    }

    @Test
    void theClientMayChooseWhenTheLinkLetsHer() throws Exception {
        addStaff("Ana");
        String bia = addStaff("Bia");
        staffRule("braids", "{\"staffChoice\": \"CLIENT_CHOOSES\"}");

        mvc.perform(get("/api/public/links/braids"))
                .andExpect(jsonPath("$.staffChoice").value("CLIENT_CHOOSES"))
                .andExpect(jsonPath("$.staff", hasSize(2)));
        book("braids", "+48600100221", ",\"staffId\": \"%s\"".formatted(bia))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.staffName").value("Bia"));
        // Bia is taken at 09:00, even though Ana is free.
        mvc.perform(get("/api/public/availability?link=braids&staff=" + bia + "&from=2027-01-05&to=2027-01-05"))
                .andExpect(jsonPath("$.days['2027-01-05']", not(hasItem(TUESDAY_9))));
        book("braids", "+48600100222", ",\"staffId\": \"%s\"".formatted(bia)).andExpect(status().isConflict());
        book("braids", "+48600100223", "").andExpect(status().isCreated()).andExpect(jsonPath("$.staffName").value("Ana"));
    }

    @Test
    void aFixedLinkAlwaysGoesToItsStaffMemberAndIgnoresTheClientsChoice() throws Exception {
        String ana = addStaff("Ana");
        String bia = addStaff("Bia");
        staffRule("braids", "{\"staffChoice\": \"FIXED\", \"staffId\": \"%s\"}".formatted(bia));

        mvc.perform(get("/api/public/links/braids"))
                .andExpect(jsonPath("$.staffChoice").value("FIXED"))
                .andExpect(jsonPath("$.staff", hasSize(0)));
        book("braids", "+48600100231", ",\"staffId\": \"%s\"".formatted(ana))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.staffName").value("Bia"));
        book("braids", "+48600100232", "").andExpect(status().isConflict());
    }

    @Test
    void theOwnerPicksAStaffMemberAndAMoveKeepsThem() throws Exception {
        addStaff("Ana");
        String bia = addStaff("Bia", "\"allServices\": true", "[{\"dayOfWeek\": 3, \"startTime\": \"09:00\", \"endTime\": \"17:00\"}]");

        // The owner may book Bia outside her hours.
        String body = mvc.perform(post("/api/owner/appointments").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"serviceId": "%s", "startAt": "%s", "fullName": "Owner client", "phone": "+48600100241", "staffId": "%s"}"""
                        .formatted(braids.id(), TUESDAY_9, bia)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.staffName").value("Bia"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");

        mvc.perform(post("/api/owner/appointments/" + id + "/reschedule").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startAt\": \"2027-01-05T11:00:00Z\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.staffName").value("Bia"));

        // A staff member who is removed leaves her appointments with her name.
        mvc.perform(delete("/api/owner/staff/" + bia).with(Users.owner())).andExpect(status().isNoContent());
        mvc.perform(get("/api/owner/appointments/" + id).with(Users.owner()))
                .andExpect(jsonPath("$.staffName").value("Bia"));
    }

    @Test
    void badStaffDetailsAreRefused() throws Exception {
        mvc.perform(post("/api/owner/staff").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\", \"color\": \"#2563eb\", \"active\": true, \"allServices\": true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/owner/staff").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Ana\", \"color\": \"blue\", \"active\": true, \"allServices\": true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/owner/staff").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Ana", "color": "#2563eb", "active": true, "allServices": true, "hours": [
                          {"dayOfWeek": 2, "startTime": "09:00", "endTime": "13:00"},
                          {"dayOfWeek": 2, "startTime": "12:00", "endTime": "15:00"}]}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/owner/staff")).andExpect(status().isUnauthorized());
    }
}
