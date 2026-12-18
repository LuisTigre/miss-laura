package com.tigtech.misslaura.booking.api;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.support.BookingFixture;
import jakarta.persistence.EntityManager;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Groups, calendars and booking links through the real API. "Now" is Monday 2027-01-04 08:00 Warsaw, so Tuesday
 * 2027-01-05 is the first bookable day. Group A and group B share one calendar and offer the fixed times 10:00 and
 * 14:00 on Tuesdays (09:00Z and 13:00Z in winter).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, BookingFixture.class})
@Transactional
class GroupsAndLinksIT {

    private static final String DAY = "2027-01-05";
    private static final String TEN = "2027-01-05T09:00:00Z";
    private static final String TWO_PM = "2027-01-05T13:00:00Z";
    private static final String GONE = "This booking link is no longer active. Please contact Miss Laura.";

    @Autowired
    MockMvc mvc;
    @Autowired
    BookingFixture fixture;
    @Autowired
    MutableClock clock;
    @Autowired
    EntityManager entityManager;

    private String calendarA;
    private String serviceId;
    private String groupA;
    private String groupB;
    private String linkA;
    private String linkB;

    @BeforeEach
    void data() throws Exception {
        clock.set(TestClockConfig.DEFAULT_NOW);
        calendarA = fixture.calendar().id().toString();
        serviceId = id(owner(post("/api/owner/services"), """
                {"name": "Braids", "slug": "braids-fixed", "description": "", "durationMinutes": 120, "priceCents": 30000,
                 "depositCents": 0, "currency": "PLN", "color": "#a8578f", "active": true, "schedulingMode": "FIXED_SLOTS"}"""));
        groupA = newGroup("Group A", calendarA);
        groupB = newGroup("Group B", calendarA);
        linkA = newLink(groupA, "Braids with Miss Laura", "braids-a");
        linkB = newLink(groupB, "Braids with Miss Laura", "braids-b");
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String owner(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String body) throws Exception {
        return send(request, body).andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
    }

    private static String id(String json) {
        return JsonPath.read(json, "$.id");
    }

    private String newGroup(String name, String calendarId) throws Exception {
        String group = id(owner(post("/api/owner/groups"), """
                {"name": "%s", "color": "#16a34a", "description": "", "priority": 0, "active": true, "calendarId": "%s", "rules": {}}"""
                .formatted(name, calendarId)));
        owner(put("/api/owner/groups/" + group + "/services"), """
                {"services": [{"serviceId": "%s"}]}""".formatted(serviceId));
        owner(put("/api/owner/groups/" + group + "/slots"), """
                {"slots": [{"dayOfWeek": 2, "startTime": "10:00", "endTime": "13:00"}, {"dayOfWeek": 2, "startTime": "14:00", "endTime": "17:00"}]}""");
        return group;
    }

    private String newLink(String group, String name, String slug) throws Exception {
        String body = owner(post("/api/owner/booking-links"), """
                {"groupId": "%s", "name": "%s", "slug": "%s", "listed": false, "active": true,
                 "rules": {"serviceSelection": "PRESET", "defaultServiceId": "%s"}}""".formatted(group, name, slug, serviceId));
        return JsonPath.read(body, "$.slug");
    }

    private ResultActions book(String link, String startAt, String name, String phone) throws Exception {
        return mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                {"linkSlug": "%s", "serviceId": "%s", "startAt": "%s", "fullName": "%s", "phone": "%s", "email": "", "notes": "", "website": null}"""
                .formatted(link, serviceId, startAt, name, phone)));
    }

    private ResultActions free(String link) throws Exception {
        return mvc.perform(get("/api/public/availability?link=" + link + "&service=" + serviceId + "&from=" + DAY + "&to=" + DAY));
    }

    private void expectGone(ResultActions result) throws Exception {
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value(GONE));
    }

    @Test
    void aBookingOnAFixedSlotHoldsTheWholeSlotRange() throws Exception {
        free(linkA).andExpect(jsonPath("$.slots['" + DAY + "'][0].startAt").value(TEN))
                .andExpect(jsonPath("$.slots['" + DAY + "'][0].endAt").value("2027-01-05T12:00:00Z"));

        book(linkA, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated())
                .andExpect(jsonPath("$.endAt").value("2027-01-05T12:00:00Z"));
    }

    @Test
    void deletingAGroupTakesItsLinksAndSlotsButKeepsItsAppointments() throws Exception {
        book(linkA, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated());

        mvc.perform(delete("/api/owner/groups/" + groupA).with(Users.owner())).andExpect(status().isNoContent());

        mvc.perform(get("/api/owner/groups/" + groupA).with(Users.owner())).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/links/" + linkA)).andExpect(status().isNotFound());
        // The appointment stays; on Postgres its group and link become null (checked against the migrations by hand).
        Object kept = entityManager.createNativeQuery("SELECT count(*) FROM booking.appointment").getSingleResult();
        assertThat(((Number) kept).longValue()).isEqualTo(1);
        free(linkB).andExpect(status().isOk());
    }

    @Test
    void theLastGroupCannotBeDeleted() throws Exception {
        String body = mvc.perform(get("/api/owner/groups").with(Users.owner())).andReturn().getResponse().getContentAsString();
        java.util.List<String> ids = JsonPath.read(body, "$[*].id");
        for (String id : ids.subList(0, ids.size() - 1)) {
            mvc.perform(delete("/api/owner/groups/" + id).with(Users.owner())).andExpect(status().isNoContent());
        }
        mvc.perform(delete("/api/owner/groups/" + ids.get(ids.size() - 1)).with(Users.owner())).andExpect(status().isConflict());
    }

    @Test
    void groupsOnOneCalendarBlockEachOtherAndGroupsOnSeparateCalendarsDoNot() throws Exception {
        book(linkA, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated());

        free(linkB).andExpect(jsonPath("$.days['" + DAY + "']", not(hasItem(TEN)))).andExpect(jsonPath("$.days['" + DAY + "']", hasItem(TWO_PM)));
        book(linkB, TEN, "Jess Miller", "+48 600 100 300").andExpect(status().isConflict());

        String calendarB = id(owner(post("/api/owner/calendars"), "{\"name\": \"Team B\", \"color\": \"#2563eb\"}"));
        mvc.perform(get("/api/owner/groups/" + groupB + "/calendar-move-check?calendarId=" + calendarB).with(Users.owner()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.overlaps", empty()));
        owner(put("/api/owner/groups/" + groupB), group("Group B", calendarB));

        free(linkB).andExpect(jsonPath("$.days['" + DAY + "']", hasItem(TEN)));
        book(linkB, TEN, "Jess Miller", "+48 600 100 300").andExpect(status().isCreated());
    }

    @Test
    void movingAGroupBackOntoABusyCalendarIsRefusedWhileTheirAppointmentsOverlap() throws Exception {
        String calendarB = id(owner(post("/api/owner/calendars"), "{\"name\": \"Team B\", \"color\": \"#2563eb\"}"));
        owner(put("/api/owner/groups/" + groupB), group("Group B", calendarB));
        book(linkA, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated());
        book(linkB, TEN, "Jess Miller", "+48 600 100 300").andExpect(status().isCreated());

        mvc.perform(get("/api/owner/groups/" + groupB + "/calendar-move-check?calendarId=" + calendarA).with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upcomingCount").value(1))
                .andExpect(jsonPath("$.overlaps", hasSize(1)));
        send(put("/api/owner/groups/" + groupB), group("Group B", calendarA)).andExpect(status().isConflict());
        mvc.perform(get("/api/owner/appointments?from=2027-01-04T00:00:00Z&to=2027-01-10T00:00:00Z").with(Users.owner()))
                .andExpect(jsonPath("$[?(@.clientName == 'Jess Miller')].calendarId").value(calendarB));
    }

    @Test
    void movingAGroupWithoutOverlapsMovesItsUpcomingAppointments() throws Exception {
        String calendarB = id(owner(post("/api/owner/calendars"), "{\"name\": \"Team B\", \"color\": \"#2563eb\"}"));
        book(linkB, TWO_PM, "Jess Miller", "+48 600 100 300").andExpect(status().isCreated());

        owner(put("/api/owner/groups/" + groupB), group("Group B", calendarB));

        mvc.perform(get("/api/owner/appointments?from=2027-01-04T00:00:00Z&to=2027-01-10T00:00:00Z").with(Users.owner()))
                .andExpect(jsonPath("$[0].calendarId").value(calendarB));
    }

    @Test
    void timeOffBlocksOnlyItsCalendarWhileWholeBusinessTimeOffBlocksEveryone() throws Exception {
        String calendarB = id(owner(post("/api/owner/calendars"), "{\"name\": \"Team B\", \"color\": \"#2563eb\"}"));
        owner(put("/api/owner/groups/" + groupB), group("Group B", calendarB));

        owner(post("/api/owner/time-blocks"), """
                {"startAt": "2027-01-05T08:30:00Z", "endAt": "2027-01-05T10:30:00Z", "reason": "Dentist", "calendarId": "%s"}""".formatted(calendarB));
        free(linkB).andExpect(jsonPath("$.days['" + DAY + "']", not(hasItem(TEN))));
        free(linkA).andExpect(jsonPath("$.days['" + DAY + "']", hasItem(TEN)));

        owner(post("/api/owner/time-blocks"), """
                {"startAt": "2027-01-05T12:30:00Z", "endAt": "2027-01-05T14:30:00Z", "reason": "Holiday"}""");
        free(linkA).andExpect(jsonPath("$.days['" + DAY + "']", not(hasItem(TWO_PM))));
        free(linkB).andExpect(jsonPath("$.days['" + DAY + "']", not(hasItem(TWO_PM))));
    }

    @Test
    void everyInactiveLinkGivesTheSameNotFoundAndExistingBookingsCanStillBeCancelled() throws Exception {
        String token = JsonPath.read(book(linkA, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.cancelToken");
        String linkId = linkId(linkA);

        owner(post("/api/owner/booking-links/" + linkId + "/revoke"), "");
        expectGone(mvc.perform(get("/api/public/links/" + linkA)));
        expectGone(free(linkA));
        expectGone(book(linkA, TWO_PM, "Beata", "+48 600 100 400"));
        expectGone(mvc.perform(get("/api/public/links/does-not-exist")));
        mvc.perform(post("/api/public/appointments/" + token + "/cancel")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        String expiring = newLink(groupA, "Expiring", "expiring");
        owner(put("/api/owner/booking-links/" + linkId(expiring) + "/access"), "{\"expiresAt\": \"2027-01-04T06:00:00Z\", \"maxBookings\": null}");
        expectGone(mvc.perform(get("/api/public/links/" + expiring)));

        String limited = newLink(groupA, "Limited", "limited");
        owner(put("/api/owner/booking-links/" + linkId(limited) + "/access"), "{\"expiresAt\": null, \"maxBookings\": 1}");
        book(limited, TWO_PM, "Celina", "+48 600 100 500").andExpect(status().isCreated());
        entityManager.clear();
        expectGone(mvc.perform(get("/api/public/links/" + limited)));
        expectGone(book(limited, TEN, "Dorota", "+48 600 100 600"));
    }

    @Test
    void regeneratingALinkRefusesTheOldAddressAndAcceptsTheNewOne() throws Exception {
        String body = owner(post("/api/owner/booking-links/" + linkId(linkA) + "/regenerate"), "");
        String fresh = JsonPath.read(body, "$.slug");

        assertThat(fresh).isNotEqualTo(linkA).startsWith("braids-a");
        expectGone(mvc.perform(get("/api/public/links/" + linkA)));
        mvc.perform(get("/api/public/links/" + fresh)).andExpect(status().isOk());
        book(fresh, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated());
        mvc.perform(get("/api/owner/booking-links/" + linkId(linkA)).with(Users.owner()))
                .andExpect(jsonPath("$.replacedByLinkId").isNotEmpty())
                .andExpect(jsonPath("$.status").value("REVOKED"));
    }

    @Test
    void aBlockedClientIsRefusedOnAnyLinkAndHerPersonalLinksStop() throws Exception {
        book(linkA, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated());
        String client = JsonPath.read(mvc.perform(get("/api/owner/clients?q=Ama").with(Users.owner())).andReturn().getResponse()
                .getContentAsString(), "$[0].id");
        String personal = JsonPath.read(owner(post("/api/owner/booking-links/personal"),
                "{\"groupId\": \"%s\", \"clientId\": \"%s\", \"expiresInHours\": 72}".formatted(groupA, client)), "$.slug");
        mvc.perform(get("/api/public/links/" + personal)).andExpect(status().isOk());

        owner(put("/api/owner/clients/" + client + "/booking-blocked"), "{\"blocked\": true}");

        expectGone(mvc.perform(get("/api/public/links/" + personal)));
        book(linkA, TWO_PM, "Ama Mensah", "+48 600 100 200").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Online booking is not available for you right now. Please contact Miss Laura."));
        book(linkB, TWO_PM, "Someone Else", "+48 600 100 999").andExpect(status().isCreated());
    }

    @Test
    void aPersonalLinkPrefillsHerDetailsOffersAnExtraDateAndStopsAfterItsLastBooking() throws Exception {
        book(linkA, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated());
        String client = JsonPath.read(mvc.perform(get("/api/owner/clients?q=Ama").with(Users.owner())).andReturn().getResponse()
                .getContentAsString(), "$[0].id");
        String personal = JsonPath.read(owner(post("/api/owner/booking-links/personal"), """
                {"groupId": "%s", "clientId": "%s", "maxBookings": 1, "startTimes": {"2027-01-09": ["12:00"]}}"""
                .formatted(groupA, client)), "$.slug");

        mvc.perform(get("/api/public/links/" + personal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personal").value(true))
                .andExpect(jsonPath("$.prefill.fullName").value("Ama Mensah"))
                .andExpect(jsonPath("$.prefill.phone").value("+48600100200"));
        mvc.perform(get("/api/public/availability?link=" + personal + "&service=" + serviceId + "&from=2027-01-09&to=2027-01-09"))
                .andExpect(jsonPath("$.days['2027-01-09']", hasItem("2027-01-09T11:00:00Z")));
        free(linkA).andExpect(status().isOk());
        mvc.perform(get("/api/public/availability?link=" + linkA + "&service=" + serviceId + "&from=2027-01-09&to=2027-01-09"))
                .andExpect(jsonPath("$.days['2027-01-09']", empty()));

        book(personal, "2027-01-09T11:00:00Z", "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated());
        entityManager.clear();
        expectGone(mvc.perform(get("/api/public/links/" + personal)));
    }

    @Test
    void clientRulesApplyThroughHerPersonalLinkOnlyAndAnonymousVisitorsGetTheLinksRules() throws Exception {
        book(linkA, TEN, "Ama Mensah", "+48 600 100 200").andExpect(status().isCreated());
        String client = JsonPath.read(mvc.perform(get("/api/owner/clients?q=Ama").with(Users.owner())).andReturn().getResponse()
                .getContentAsString(), "$[0].id");
        owner(put("/api/owner/clients/" + client + "/rules"), "{\"maxAdvanceDays\": 2, \"showPrices\": false}");
        String personal = JsonPath.read(owner(post("/api/owner/booking-links/personal"),
                "{\"groupId\": \"%s\", \"clientId\": \"%s\"}".formatted(groupA, client)), "$.slug");

        mvc.perform(get("/api/public/links/" + personal))
                .andExpect(jsonPath("$.maxAdvanceDays").value(2))
                .andExpect(jsonPath("$.showPrices").value(false));
        mvc.perform(get("/api/public/links/" + linkA))
                .andExpect(jsonPath("$.maxAdvanceDays").value(60))
                .andExpect(jsonPath("$.showPrices").value(true));

        mvc.perform(get("/api/public/availability?link=" + personal + "&service=" + serviceId + "&from=2027-01-12&to=2027-01-12"))
                .andExpect(jsonPath("$.days['2027-01-12']", empty()));
        mvc.perform(get("/api/public/availability?link=" + linkA + "&service=" + serviceId + "&from=2027-01-12&to=2027-01-12"))
                .andExpect(jsonPath("$.days['2027-01-12']", hasItem("2027-01-12T09:00:00Z")));
    }

    @Test
    void aThirdGroupIsCreatedWithServicesSlotsAndRulesAndBookedWithoutTouchingCode() throws Exception {
        String groupC = newGroup("Group C", calendarA);
        owner(put("/api/owner/groups/" + groupC), """
                {"name": "Group C", "color": "#7c3aed", "description": "", "priority": 5, "active": true, "calendarId": "%s",
                 "rules": {"showPrices": false, "serviceSelection": "TIME_ONLY", "timeOnlyDurationMinutes": 120}}""".formatted(calendarA));
        String timeOnly = JsonPath.read(owner(post("/api/owner/booking-links"), """
                {"groupId": "%s", "name": "Pick a time", "slug": "pick-a-time", "listed": false, "active": true, "rules": {}}"""
                .formatted(groupC)), "$.slug");

        mvc.perform(get("/api/public/links/" + timeOnly))
                .andExpect(jsonPath("$.serviceSelection").value("TIME_ONLY"))
                .andExpect(jsonPath("$.timeOnlyDurationMinutes").value(120))
                .andExpect(jsonPath("$.showPrices").value(false));
        mvc.perform(get("/api/public/availability?link=" + timeOnly + "&from=" + DAY + "&to=" + DAY))
                .andExpect(jsonPath("$.days['" + DAY + "']", hasItem(TEN)));
        mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                        {"linkSlug": "%s", "startAt": "%s", "fullName": "Kasia", "phone": "+48 600 100 700", "email": "", "notes": "", "website": null}"""
                        .formatted(timeOnly, TEN)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.showPrices").value(false));
        free(linkA).andExpect(jsonPath("$.days['" + DAY + "']", not(hasItem(TEN))));
    }

    private String group(String name, String calendarId) {
        return """
                {"name": "%s", "color": "#16a34a", "description": "", "priority": 0, "active": true, "calendarId": "%s", "rules": {}}"""
                .formatted(name, calendarId);
    }

    private String linkId(String slug) throws Exception {
        String body = mvc.perform(get("/api/owner/booking-links?includeInactive=true").with(Users.owner())).andReturn().getResponse().getContentAsString();
        java.util.List<String> ids = JsonPath.read(body, "$[?(@.slug == '" + slug + "')].id");
        assertThat(ids).hasSize(1);
        return ids.get(0);
    }
}
