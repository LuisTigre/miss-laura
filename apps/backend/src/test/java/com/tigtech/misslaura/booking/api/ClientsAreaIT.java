package com.tigtech.misslaura.booking.api;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.booking.application.PaymentTestConfig;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Part 3 end to end: services done per appointment, the Clients page filters, segments, CSV exports and marketing consent.
 * "Now" is Monday 2027-01-04 08:00 Warsaw; owner bookings may be placed at any free time, also in the past.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class, BookingFixture.class})
@Transactional
class ClientsAreaIT {

    private static final String PAST_1 = "2026-10-05T08:00:00Z";
    private static final String PAST_2 = "2026-11-05T08:00:00Z";
    private static final String PAST_3 = "2026-12-14T08:00:00Z";
    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";
    private static final String TUESDAY_13 = "2027-01-05T12:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    ClientRepository clients;
    @Autowired
    MutableClock clock;

    private ServiceView braids;
    private ServiceView takedown;
    private ClientGroupView group;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 240, 40000, "PLN", "#c2410c", true));
        takedown = catalog.create(new ServiceCommand("Takedown", "takedown", null, 60, 5000, "PLN", "#0f766e", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        group = fixture.openWeek(week);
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

    private UUID client(String name, String phone, String email) throws Exception {
        var c = new com.tigtech.misslaura.booking.infrastructure.ClientEntity();
        c.setFullName(name);
        c.setPhone(phone);
        c.setEmail(email);
        c.setGroupId(group.id());
        return clients.save(c).getId();
    }

    /** Books the client at the given time with a fixed length and no service (as a time-only booking). */
    private UUID book(UUID clientId, String startAt, int minutes) throws Exception {
        String json = body(owner(post("/api/owner/appointments"), """
                {"groupId": "%s", "startAt": "%s", "clientId": "%s", "durationMinutes": %d}"""
                .formatted(group.id(), startAt, clientId, minutes)).andExpect(status().isCreated()));
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }

    private ResultActions attach(UUID appointmentId, ServiceView service) throws Exception {
        return owner(post("/api/owner/appointments/" + appointmentId + "/services"), "{\"serviceId\": \"%s\"}".formatted(service.id()));
    }

    private void done(UUID clientId, String startAt, ServiceView... services) throws Exception {
        UUID appointment = book(clientId, startAt, 60);
        for (ServiceView s : services) {
            attach(appointment, s).andExpect(status().isOk());
        }
    }

    // ---- services done -------------------------------------------------------------------------------------

    @Test
    void attachedServicesCopyThePriceAndTheTotalIsTheirSum() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID id = book(ama, TUESDAY_9, 360);

        attach(id, braids).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.servicesDone", hasSize(1)))
                .andExpect(jsonPath("$.appointment.servicesDone[0].name").value("Braids"))
                .andExpect(jsonPath("$.appointment.servicesDone[0].priceCents").value(40000))
                .andExpect(jsonPath("$.appointment.servicesDone[0].durationMinutes").value(240))
                .andExpect(jsonPath("$.appointment.totalCents").value(40000));
        attach(id, takedown).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.servicesDone", hasSize(2)))
                .andExpect(jsonPath("$.appointment.totalCents").value(45000))
                .andExpect(jsonPath("$.appointment.priceCents").value(0));
    }

    @Test
    void theCopiedPriceIsTheClientsOwnPriceWhenTheOwnerBooksHerAndCanBeEdited() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", null);
        owner(put("/api/owner/clients/" + ama + "/prices"), "{\"prices\": [{\"serviceId\": \"%s\", \"priceCents\": 35000}]}".formatted(braids.id()))
                .andExpect(status().isOk());
        UUID id = book(ama, TUESDAY_9, 240);

        String json = body(attach(id, braids).andExpect(status().isOk()).andExpect(jsonPath("$.appointment.servicesDone[0].priceCents").value(35000)));
        String rowId = JsonPath.read(json, "$.appointment.servicesDone[0].id");

        owner(put("/api/owner/appointments/" + id + "/services/" + rowId), "{\"priceCents\": 30000}").andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.servicesDone[0].priceCents").value(30000))
                .andExpect(jsonPath("$.appointment.totalCents").value(30000));
        owner(put("/api/owner/appointments/" + id + "/services/" + rowId), "{\"priceCents\": -1}").andExpect(status().isBadRequest());
    }

    @Test
    void anExplicitPriceOverridesTheCopiedOne() throws Exception {
        UUID id = book(client("Ama Mensah", "+48600111222", null), TUESDAY_9, 240);

        owner(post("/api/owner/appointments/" + id + "/services"), "{\"serviceId\": \"%s\", \"priceCents\": 12345}".formatted(braids.id()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.appointment.servicesDone[0].priceCents").value(12345));
    }

    @Test
    void anAgreedPriceStillWinsOverTheAttachedServices() throws Exception {
        UUID id = book(client("Ama Mensah", "+48600111222", null), TUESDAY_9, 240);
        attach(id, braids).andExpect(status().isOk());

        owner(put("/api/owner/appointments/" + id + "/agreed-price"), "{\"agreedPriceCents\": 25000}")
                .andExpect(jsonPath("$.totalCents").value(25000))
                .andExpect(jsonPath("$.servicesDone", hasSize(1)));
        owner(put("/api/owner/appointments/" + id + "/agreed-price"), "{\"agreedPriceCents\": null}")
                .andExpect(jsonPath("$.totalCents").value(40000));
    }

    @Test
    void aServiceCanBeAttachedOnlyOnceAndRemovedAgain() throws Exception {
        UUID id = book(client("Ama Mensah", "+48600111222", null), TUESDAY_9, 240);
        String json = body(attach(id, braids).andExpect(status().isOk()));
        String rowId = JsonPath.read(json, "$.appointment.servicesDone[0].id");

        attach(id, braids).andExpect(status().isConflict());
        owner(delete("/api/owner/appointments/" + id + "/services/" + rowId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.servicesDone", hasSize(0)))
                .andExpect(jsonPath("$.appointment.totalCents").value(0));
        owner(delete("/api/owner/appointments/" + id + "/services/" + rowId)).andExpect(status().isNotFound());
        owner(post("/api/owner/appointments/" + id + "/services"), "{\"serviceId\": \"%s\"}".formatted(UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void aCancelledAppointmentHasNoServicesDone() throws Exception {
        UUID id = book(client("Ama Mensah", "+48600111222", null), TUESDAY_9, 240);
        owner(post("/api/owner/appointments/" + id + "/cancel")).andExpect(status().isOk());

        attach(id, braids).andExpect(status().isConflict());
    }

    @Test
    void aCompletedAppointmentCanGetServicesAndTheCalendarIsNeverTouched() throws Exception {
        UUID id = book(client("Ama Mensah", "+48600111222", null), PAST_1, 360);
        owner(post("/api/owner/appointments/" + id + "/status"), "{\"status\": \"COMPLETED\"}").andExpect(status().isOk());

        attach(id, braids).andExpect(status().isOk())
                .andExpect(jsonPath("$.lengthOffer").doesNotExist())
                .andExpect(jsonPath("$.appointment.totalCents").value(40000));
        owner(post("/api/owner/appointments/" + id + "/services/apply-length")).andExpect(status().isConflict());
        owner(get("/api/owner/appointments/" + id)).andExpect(jsonPath("$.endAt").value("2026-10-05T14:00:00Z"));
    }

    @Test
    void aFutureAppointmentIsOfferedTheNewLengthAndOnlyChangesWhenTheOwnerConfirms() throws Exception {
        UUID id = book(client("Ama Mensah", "+48600111222", null), TUESDAY_9, 360);

        attach(id, braids).andExpect(status().isOk())
                .andExpect(jsonPath("$.lengthOffer.durationMinutes").value(240))
                .andExpect(jsonPath("$.lengthOffer.endAt").value("2027-01-05T12:00:00Z"))
                .andExpect(jsonPath("$.lengthOffer.fits").value(true))
                .andExpect(jsonPath("$.lengthOffer.overlaps", hasSize(0)));
        owner(get("/api/owner/appointments/" + id)).andExpect(jsonPath("$.endAt").value("2027-01-05T14:00:00Z"));

        owner(post("/api/owner/appointments/" + id + "/services/apply-length")).andExpect(status().isOk())
                .andExpect(jsonPath("$.endAt").value("2027-01-05T12:00:00Z"));
        owner(post("/api/owner/appointments/" + id + "/services/apply-length")).andExpect(status().isConflict());
    }

    @Test
    void aLongerAppointmentThatWouldOverlapTheNextBookingIsWarnedAboutAndRefused() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID id = book(ama, TUESDAY_9, 60);
        UUID next = book(client("Anna Kowalska", "+48600999888", null), "2027-01-05T10:00:00Z", 60);

        attach(id, braids).andExpect(status().isOk())
                .andExpect(jsonPath("$.lengthOffer.fits").value(false))
                .andExpect(jsonPath("$.lengthOffer.overlaps", hasSize(1)))
                .andExpect(jsonPath("$.lengthOffer.overlaps[0].id").value(next.toString()));
        owner(post("/api/owner/appointments/" + id + "/services/apply-length")).andExpect(status().isConflict());
        owner(get("/api/owner/appointments/" + id)).andExpect(jsonPath("$.endAt").value("2027-01-05T09:00:00Z"));
    }

    @Test
    void theClientSheetListsHerBookingsWithTheServicesDone() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", null);
        done(ama, PAST_1, braids, takedown);

        owner(get("/api/owner/clients/" + ama)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointments[0].servicesDone", hasSize(2)))
                .andExpect(jsonPath("$.client.marketingConsent").value(false));
    }

    // ---- the Clients page ----------------------------------------------------------------------------------

    private void history() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", "ama@example.com");
        UUID anna = client("Anna Kowalska", "+48600999888", "anna@example.com");
        UUID eve = client("Eve Nowak", "+48600555000", null);
        done(ama, PAST_1, braids);
        done(ama, PAST_2, braids, takedown);
        done(anna, PAST_3, takedown);
        owner(put("/api/owner/clients/" + ama + "/marketing-consent"), "{\"consent\": true}").andExpect(status().isOk());
        owner(put("/api/owner/clients/" + eve + "/marketing-consent"), "{\"consent\": true}").andExpect(status().isOk());
    }

    @Test
    void theClientsPageShowsGroupServicesDoneVisitsAndLastVisit() throws Exception {
        history();

        owner(get("/api/owner/clients/directory")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].fullName").value("Ama Mensah"))
                .andExpect(jsonPath("$[0].groupName").value("Everyone"))
                .andExpect(jsonPath("$[0].visits").value(2))
                .andExpect(jsonPath("$[0].lastVisit").value("2026-11-05T08:00:00Z"))
                .andExpect(jsonPath("$[0].servicesDone[0].name").value("Braids"))
                .andExpect(jsonPath("$[0].servicesDone[0].times").value(2))
                .andExpect(jsonPath("$[0].servicesDone[1].name").value("Takedown"))
                .andExpect(jsonPath("$[2].fullName").value("Eve Nowak"))
                .andExpect(jsonPath("$[2].visits").value(0))
                .andExpect(jsonPath("$[2].lastVisit").doesNotExist());
    }

    @Test
    void servicesDoneAnyAndAllFilterTheList() throws Exception {
        history();

        owner(get("/api/owner/clients/directory?services=" + braids.id() + "&services=" + takedown.id()))
                .andExpect(jsonPath("$", hasSize(2)));
        owner(get("/api/owner/clients/directory?serviceMatch=ALL&services=" + braids.id() + "&services=" + takedown.id()))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].fullName").value("Ama Mensah"));
        owner(get("/api/owner/clients/directory?services=" + takedown.id())).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void lastVisitVisitCountConsentAndSearchFilterTheList() throws Exception {
        history();

        owner(get("/api/owner/clients/directory?lastVisitBefore=2026-12-01")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Ama Mensah"));
        owner(get("/api/owner/clients/directory?lastVisitAfter=2026-12-01")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Anna Kowalska"));
        owner(get("/api/owner/clients/directory?notSeenForMonths=1")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Ama Mensah"));
        owner(get("/api/owner/clients/directory?minVisits=2")).andExpect(jsonPath("$", hasSize(1)));
        owner(get("/api/owner/clients/directory?maxVisits=0")).andExpect(jsonPath("$[0].fullName").value("Eve Nowak"));
        owner(get("/api/owner/clients/directory?marketingConsent=true")).andExpect(jsonPath("$", hasSize(2)));
        owner(get("/api/owner/clients/directory?marketingConsent=false")).andExpect(jsonPath("$[0].fullName").value("Anna Kowalska"));
        owner(get("/api/owner/clients/directory?group=" + group.id())).andExpect(jsonPath("$", hasSize(3)));
        owner(get("/api/owner/clients/directory?group=" + UUID.randomUUID())).andExpect(jsonPath("$", hasSize(0)));
        owner(get("/api/owner/clients/directory?q=kowalska")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void bookingsThatDidNotTakePlaceAreNotVisits() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", null);
        UUID cancelled = book(ama, PAST_1, 60);
        attach(cancelled, braids).andExpect(status().isOk());
        owner(post("/api/owner/appointments/" + cancelled + "/cancel")).andExpect(status().isOk());
        UUID noShow = book(ama, PAST_2, 60);
        attach(noShow, braids).andExpect(status().isOk());
        owner(post("/api/owner/appointments/" + noShow + "/status"), "{\"status\": \"NO_SHOW\"}").andExpect(status().isOk());
        UUID upcoming = book(ama, TUESDAY_9, 60);
        attach(upcoming, braids).andExpect(status().isOk());

        owner(get("/api/owner/clients/directory")).andExpect(jsonPath("$[0].visits").value(0))
                .andExpect(jsonPath("$[0].servicesDone", hasSize(0)));
    }

    @Test
    void aBookingThatAlreadyStartedCountsEvenIfItWasNeverMarkedCompleted() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", null);
        done(ama, PAST_1, braids);

        owner(get("/api/owner/clients/directory")).andExpect(jsonPath("$[0].visits").value(1))
                .andExpect(jsonPath("$[0].servicesDone[0].name").value("Braids"));
    }

    // ---- CSV -----------------------------------------------------------------------------------------------

    @Test
    void theRecordsExportHasEveryoneAndSaysItIsNotForMarketing() throws Exception {
        history();

        String csv = body(owner(get("/api/owner/clients/export.csv")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("not-for-marketing")))
                .andExpect(header().string("Content-Type", containsString("text/csv"))));

        assertThat(csv).startsWith("\uFEFFName,Phone,Email,Instagram,Group,Services,Last visit\r\n");
        assertThat(csv).contains("Ama Mensah,+48600111222,ama@example.com,,Everyone,Braids; Takedown,2026-11-05\r\n")
                .contains("Anna Kowalska").contains("Eve Nowak");
    }

    @Test
    void aCampaignExportNeverIncludesAClientWithoutConsentWhateverTheFiltersSay() throws Exception {
        history();

        String csv = body(owner(get("/api/owner/clients/export.csv?purpose=CAMPAIGN&marketingConsent=false"))
                .andExpect(header().string("Content-Disposition", not(containsString("not-for-marketing")))));

        assertThat(csv).contains("Ama Mensah").contains("Eve Nowak").doesNotContain("Anna Kowalska");
    }

    @Test
    void theCsvKeepsPhoneNumbersAndDefusesFormulas() throws Exception {
        UUID evil = client("=HYPERLINK(\"http://evil\")", "+48 600 100 200", null);
        owner(put("/api/owner/clients/" + evil + "/marketing-consent"), "{\"consent\": true}").andExpect(status().isOk());

        String csv = body(owner(get("/api/owner/clients/export.csv?purpose=CAMPAIGN")));

        assertThat(csv).contains("+48 600 100 200").contains("\"'=HYPERLINK(\"\"http://evil\"\")\"");
    }

    // ---- segments ------------------------------------------------------------------------------------------

    private String segment(String name, String filterJson) throws Exception {
        return body(owner(post("/api/owner/segments"), "{\"name\": \"%s\", \"filter\": %s}".formatted(name, filterJson))
                .andExpect(status().isCreated()));
    }

    @Test
    void aSegmentIsSavedWithALiveCountAndAConsentingCount() throws Exception {
        history();

        String json = segment("Braids clients not seen in a month", "{\"serviceIds\": [\"%s\"], \"notSeenForMonths\": 1}".formatted(braids.id()));
        String id = JsonPath.read(json, "$.id");

        assertThat((Integer) JsonPath.read(json, "$.count")).isEqualTo(1);
        assertThat((Integer) JsonPath.read(json, "$.campaignCount")).isEqualTo(1);
        owner(get("/api/owner/segments")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].filter.serviceMatch").value("ANY"))
                .andExpect(jsonPath("$[0].filter.notSeenForMonths").value(1));
        owner(get("/api/owner/segments/" + id + "/clients")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Ama Mensah"));
    }

    @Test
    void theCountMovesWithTheDataAndConsentIsCountedSeparately() throws Exception {
        history();
        segment("Takedown clients", "{\"serviceIds\": [\"%s\"]}".formatted(takedown.id()));
        owner(get("/api/owner/segments")).andExpect(jsonPath("$[0].count").value(2)).andExpect(jsonPath("$[0].campaignCount").value(1));

        UUID anna = clients.findAll().stream().filter(c -> c.getFullName().startsWith("Anna")).findFirst().orElseThrow().getId();
        owner(put("/api/owner/clients/" + anna + "/marketing-consent"), "{\"consent\": true}").andExpect(status().isOk());

        owner(get("/api/owner/segments")).andExpect(jsonPath("$[0].count").value(2)).andExpect(jsonPath("$[0].campaignCount").value(2));
    }

    @Test
    void aSegmentExportDefaultsToConsentingClientsOnly() throws Exception {
        history();
        String id = JsonPath.read(segment("Takedown clients", "{\"serviceIds\": [\"%s\"]}".formatted(takedown.id())), "$.id");

        String campaign = body(owner(get("/api/owner/segments/" + id + "/export.csv"))
                .andExpect(header().string("Content-Disposition", containsString("campaign-takedown-clients"))));
        String records = body(owner(get("/api/owner/segments/" + id + "/export.csv?purpose=RECORDS")));

        assertThat(campaign).contains("Ama Mensah").doesNotContain("Anna Kowalska");
        assertThat(records).contains("Ama Mensah").contains("Anna Kowalska");
    }

    @Test
    void aSegmentCanBeRenamedChangedAndDeletedWithoutTouchingClients() throws Exception {
        history();
        String id = JsonPath.read(segment("Everyone", "{}"), "$.id");

        owner(put("/api/owner/segments/" + id), "{\"name\": \"Regulars\", \"filter\": {\"minVisits\": 2}}").andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Regulars")).andExpect(jsonPath("$.count").value(1));
        owner(delete("/api/owner/segments/" + id)).andExpect(status().isNoContent());
        owner(get("/api/owner/segments/" + id + "/clients")).andExpect(status().isNotFound());
        assertThat(clients.count()).isEqualTo(3);
    }

    @Test
    void thePreviewCountsWithoutSaving() throws Exception {
        history();

        owner(post("/api/owner/segments/preview"), "{\"marketingConsent\": true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2)).andExpect(jsonPath("$.campaignCount").value(2));
        owner(get("/api/owner/segments")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void aSegmentWithABadFilterOrNoNameIsRefused() throws Exception {
        owner(post("/api/owner/segments"), "{\"name\": \"\", \"filter\": {}}").andExpect(status().isBadRequest());
        owner(post("/api/owner/segments"), "{\"name\": \"x\", \"filter\": {\"serviceIds\": [\"%s\"]}}".formatted(UUID.randomUUID()))
                .andExpect(status().isBadRequest());
        owner(post("/api/owner/segments"), "{\"name\": \"x\", \"filter\": {\"minVisits\": 5, \"maxVisits\": 1}}").andExpect(status().isBadRequest());
        owner(post("/api/owner/segments"), "{\"name\": \"x\", \"filter\": {\"notSeenForMonths\": 0}}").andExpect(status().isBadRequest());
        owner(post("/api/owner/segments"), "{\"name\": \"x\", \"filter\": {\"groupId\": \"%s\"}}".formatted(UUID.randomUUID()))
                .andExpect(status().isBadRequest());
    }

    // ---- marketing consent ---------------------------------------------------------------------------------

    private ResultActions publicBooking(String startAt, String phone, String extra) throws Exception {
        String slug = fixture.syncedLinkSlug(braids);
        return mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                {"linkSlug": "%s", "startAt": "%s", "fullName": "Anna Kowalska", "phone": "%s", "email": "anna@example.com"%s}
                """.formatted(slug, startAt, phone, extra)));
    }

    @Test
    void theBookingFormRecordsConsentOnlyWhenTheBoxIsTicked() throws Exception {
        publicBooking(TUESDAY_9, "+48 600 999 888", "").andExpect(status().isCreated());
        var untouched = clients.findAll().get(0);
        assertThat(untouched.isMarketingConsent()).isFalse();
        assertThat(untouched.getMarketingConsentAt()).isNull();

        publicBooking(TUESDAY_13, "+48 600 999 888", ", \"marketingConsent\": true").andExpect(status().isCreated());
        var consenting = clients.findAll().get(0);
        assertThat(consenting.isMarketingConsent()).isTrue();
        assertThat(consenting.getMarketingConsentAt()).isEqualTo(TestClockConfig.DEFAULT_NOW);
        assertThat(consenting.getMarketingConsentSource().name()).isEqualTo("BOOKING_FORM");
        assertThat(clients.count()).isEqualTo(1);
    }

    @Test
    void aLaterBookingWithoutTheTickDoesNotWithdrawConsent() throws Exception {
        publicBooking(TUESDAY_9, "+48 600 999 888", ", \"marketingConsent\": true").andExpect(status().isCreated());
        clock.set(TestClockConfig.DEFAULT_NOW.plusSeconds(3600));
        publicBooking(TUESDAY_13, "+48 600 999 888", ", \"marketingConsent\": false").andExpect(status().isCreated());

        var client = clients.findAll().get(0);
        assertThat(client.isMarketingConsent()).isTrue();
        assertThat(client.getMarketingConsentAt()).isEqualTo(TestClockConfig.DEFAULT_NOW);
    }

    @Test
    void theOwnerRecordsConsentGivenInPersonAndCanWithdrawIt() throws Exception {
        UUID ama = client("Ama Mensah", "+48600111222", null);

        owner(put("/api/owner/clients/" + ama + "/marketing-consent"), "{\"consent\": true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.marketingConsent").value(true))
                .andExpect(jsonPath("$.marketingConsentAt").value("2027-01-04T07:00:00Z"))
                .andExpect(jsonPath("$.marketingConsentSource").value("IN_PERSON"));
        owner(put("/api/owner/clients/" + ama + "/marketing-consent"), "{\"consent\": false}").andExpect(status().isOk())
                .andExpect(jsonPath("$.marketingConsent").value(false))
                .andExpect(jsonPath("$.marketingConsentAt").doesNotExist());
        owner(put("/api/owner/clients/" + UUID.randomUUID() + "/marketing-consent"), "{\"consent\": true}").andExpect(status().isNotFound());
    }

    @Test
    void aBotThatFillsTheHoneypotNeverGivesConsent() throws Exception {
        publicBooking(TUESDAY_9, "+48 600 999 888", ", \"marketingConsent\": true, \"website\": \"http://spam\"").andExpect(status().isCreated());

        assertThat(clients.count()).isZero();
    }

    // ---- security ------------------------------------------------------------------------------------------

    @Test
    void theNewOwnerEndpointsRefuseAnyoneButTheOwner() throws Exception {
        UUID id = UUID.randomUUID();
        for (MockHttpServletRequestBuilder request : List.of(
                get("/api/owner/clients/directory"), get("/api/owner/clients/export.csv"), get("/api/owner/segments"),
                post("/api/owner/segments/preview").contentType(MediaType.APPLICATION_JSON).content("{}"),
                get("/api/owner/segments/" + id + "/export.csv"),
                put("/api/owner/clients/" + id + "/marketing-consent").contentType(MediaType.APPLICATION_JSON).content("{\"consent\": true}"),
                post("/api/owner/appointments/" + id + "/services").contentType(MediaType.APPLICATION_JSON).content("{}"))) {
            mvc.perform(request.with(Users.customer())).andExpect(status().isForbidden());
            mvc.perform(request).andExpect(status().is4xxClientError());
        }
    }
}
