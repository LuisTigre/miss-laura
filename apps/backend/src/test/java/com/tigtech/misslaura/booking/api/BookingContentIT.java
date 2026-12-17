package com.tigtech.misslaura.booking.api;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.application.ClientPriceService;
import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.booking.application.ClientService;
import com.tigtech.misslaura.booking.domain.ClientIdentity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.GroupCommand;
import com.tigtech.misslaura.catalog.application.LinkCommand;
import com.tigtech.misslaura.catalog.application.PersonalLinkCommand;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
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
import com.tigtech.misslaura.shared.domain.ApplicationException;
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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Part 2 end to end: surveys, the agreed price, payment modes, client prices and the emails built from them.
 * "Now" is Monday 2027-01-04 08:00 Warsaw; Tuesday 09:00 Warsaw is 08:00Z.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class, BookingFixture.class})
@Transactional
class BookingContentIT {

    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";
    private static final String TUESDAY_12 = "2027-01-05T11:00:00Z";
    private static final String TUESDAY_14 = "2027-01-05T13:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    ClientGroupService groups;
    @Autowired
    BookingLinkService links;
    @Autowired
    ClientService clientService;
    @Autowired
    ClientPriceService clientPrices;
    @Autowired
    ClientRepository clients;
    @Autowired
    AppointmentRepository appointments;
    @Autowired
    AppointmentManagementService management;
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
    private BookingLinkView link;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        sender.reset();
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 60, 30000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        group = fixture.openWeek(week);
        link = links.list(group.id(), true).stream().filter(l -> l.slug().equals("braids")).findFirst().orElseThrow();
        notificationSettings.update(new NotificationSettings("laura@example.com", true, true, true, 24));
    }

    // ---- helpers -------------------------------------------------------------------------------------------

    private void linkRules(RuleSet rules) {
        link = links.update(link.id(), new LinkCommand(link.groupId(), link.name(), link.slug(), link.description(), link.listed(),
                link.active(), rules, link.serviceIds(), link.note()));
    }

    private static RuleSet presetWith(UUID serviceId, Boolean askAgreedPrice, UUID surveyId, Boolean noSurvey, Set<PaymentMode> modes,
                                      String instructions, String confirmation, String welcome) {
        return new RuleSet(null, null, null, null, null, ServiceSelection.PRESET, serviceId, null, askAgreedPrice, surveyId, noSurvey,
                modes, instructions, confirmation, welcome, null);
    }

    private ResultActions owner(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String createSurvey(String position) throws Exception {
        String body = owner(post("/api/owner/surveys"), """
                {"name": "Braids intake", "intro": "A few questions", "position": "%s", "questions": [
                  {"id": "%s", "label": "Hair length", "type": "SINGLE_CHOICE", "options": ["Short", "Long"], "required": true},
                  {"id": "%s", "label": "Anything else?", "type": "LONG_TEXT", "required": false}
                ]}""".formatted(position, UUID.randomUUID(), UUID.randomUUID()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String question(String surveyJson, String label) {
        List<String> ids = JsonPath.read(surveyJson, "$.questions[?(@.label=='" + label + "')].id");
        return ids.get(0);
    }

    private ResultActions book(String startAt, String phone, String extraJson) throws Exception {
        return book(startAt, phone, "anna@example.com", extraJson);
    }

    private ResultActions book(String startAt, String phone, String email, String extraJson) throws Exception {
        return mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                {"linkSlug": "%s", "startAt": "%s", "fullName": "Anna Kowalska", "phone": "%s", "email": "%s"%s}
                """.formatted(link.slug(), startAt, phone, email, extraJson)));
    }

    private AppointmentEntity theOnlyAppointment() {
        assertThat(appointments.count()).isEqualTo(1);
        return appointments.findAll().get(0);
    }

    // ---- surveys -------------------------------------------------------------------------------------------

    @Test
    void aSurveyOnTheLinkAppearsOnThePageAndItsRequiredQuestionsAreEnforced() throws Exception {
        String surveyId = createSurvey("BEFORE_TIME");
        linkRules(presetWith(braids.id(), null, UUID.fromString(surveyId), null, null, null, null, null));

        mvc.perform(get("/api/public/links/" + link.slug()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.survey.position").value("BEFORE_TIME"))
                .andExpect(jsonPath("$.survey.intro").value("A few questions"))
                .andExpect(jsonPath("$.survey.questions", hasSize(2)))
                .andExpect(jsonPath("$.survey.questions[0].label").value("Hair length"));

        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Hair length")));
        assertThat(appointments.count()).isZero();

        String survey = owner(get("/api/owner/surveys/" + surveyId), "").andReturn().getResponse().getContentAsString();
        String hairId = question(survey, "Hair length");
        book(TUESDAY_9, "+48 600 100 200", ", \"answers\": {\"" + hairId + "\": \"Medium\"}").andExpect(status().isBadRequest());

        book(TUESDAY_9, "+48 600 100 200", ", \"answers\": {\"" + hairId + "\": \"Long\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.answers[0]").value("Hair length: Long"));
        assertThat(theOnlyAppointment().getAnswers().values()).extracting("label", "answer").containsExactly(
                org.assertj.core.groups.Tuple.tuple("Hair length", "Long"));
    }

    @Test
    void aLinkCanTurnTheSurveyOffAndAGroupSurveyIsInheritedByItsLinks() throws Exception {
        String surveyId = createSurvey("AFTER_TIME");
        groups.update(group.id(), new GroupCommand(group.name(), group.slug(), group.color(), group.description(), group.priority(),
                group.active(), group.calendarId(), new RuleSet(null, null, null, null, null, null, null, null, null,
                UUID.fromString(surveyId), null, null, null, null, null, null)));

        mvc.perform(get("/api/public/links/" + link.slug())).andExpect(jsonPath("$.survey.position").value("AFTER_TIME"));

        linkRules(presetWith(braids.id(), null, null, true, null, null, null, null));
        mvc.perform(get("/api/public/links/" + link.slug())).andExpect(jsonPath("$.survey").doesNotExist());
        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isCreated());
    }

    @Test
    void editingASurveyNeverChangesPastAnswersAndDeletingAnAnsweredQuestionOnlyDeactivatesIt() throws Exception {
        String surveyId = createSurvey("AFTER_TIME");
        linkRules(presetWith(braids.id(), null, UUID.fromString(surveyId), null, null, null, null, null));
        String survey = owner(get("/api/owner/surveys/" + surveyId), "").andReturn().getResponse().getContentAsString();
        String hairId = question(survey, "Hair length");
        String extraId = question(survey, "Anything else?");
        book(TUESDAY_9, "+48 600 100 200", ", \"answers\": {\"" + hairId + "\": \"Short\", \"" + extraId + "\": \"Curly ends\"}")
                .andExpect(status().isCreated());

        owner(put("/api/owner/surveys/" + surveyId), """
                {"name": "Braids intake", "position": "AFTER_TIME", "questions": [
                  {"id": "%s", "label": "How long is your hair now?", "type": "SINGLE_CHOICE", "options": ["Short", "Long"], "required": true}
                ]}""".formatted(hairId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[?(@.id=='" + extraId + "')].active").value(false))
                .andExpect(jsonPath("$.questions[?(@.id=='" + hairId + "')].label").value("How long is your hair now?"));

        assertThat(theOnlyAppointment().getAnswers().values()).extracting("label")
                .containsExactlyInAnyOrder("Hair length", "Anything else?");
        mvc.perform(get("/api/public/links/" + link.slug())).andExpect(jsonPath("$.survey.questions", hasSize(1)));
    }

    @Test
    void aSurveyInUseCannotBeDeletedButAnUnusedOneCan() throws Exception {
        String surveyId = createSurvey("AFTER_TIME");
        linkRules(presetWith(braids.id(), null, UUID.fromString(surveyId), null, null, null, null, null));

        owner(delete("/api/owner/surveys/" + surveyId), "").andExpect(status().isConflict());
        owner(get("/api/owner/surveys"), "").andExpect(jsonPath("$[0].usedBy.links[0]").value("Braids"));

        linkRules(presetWith(braids.id(), null, null, null, null, null, null, null));
        owner(delete("/api/owner/surveys/" + surveyId), "").andExpect(status().isNoContent());
    }

    @Test
    void aRuleCannotPointAtASurveyThatDoesNotExist() {
        assertThatThrownBy(() -> groups.update(group.id(), new GroupCommand(group.name(), group.slug(), group.color(), group.description(),
                group.priority(), group.active(), group.calendarId(), new RuleSet(null, null, null, null, null, null, null, null, null,
                UUID.randomUUID(), null, null, null, null, null, null))))
                .isInstanceOf(ApplicationException.class);
    }

    // ---- agreed price --------------------------------------------------------------------------------------

    @Test
    void whenTheLinkAsksForAnAgreedPriceItIsRequiredAndBecomesTheTotal() throws Exception {
        linkRules(presetWith(braids.id(), true, null, null, null, null, null, null));
        mvc.perform(get("/api/public/links/" + link.slug())).andExpect(jsonPath("$.askAgreedPrice").value(true));

        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("agreed price")));
        book(TUESDAY_9, "+48 600 100 200", ", \"agreedPriceCents\": 0").andExpect(status().isBadRequest());

        book(TUESDAY_9, "+48 600 100 200", ", \"agreedPriceCents\": 25000")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.agreedPriceCents").value(25000))
                .andExpect(jsonPath("$.priceCents").value(30000));
        var saved = theOnlyAppointment();
        assertThat(saved.getAgreedPriceCents()).isEqualTo(25000);
        assertThat(saved.toView().totalCents()).isEqualTo(25000);
    }

    @Test
    void anAgreedPriceSentToALinkThatDoesNotAskForOneIsIgnored() throws Exception {
        book(TUESDAY_9, "+48 600 100 200", ", \"agreedPriceCents\": 100").andExpect(status().isCreated());

        assertThat(theOnlyAppointment().getAgreedPriceCents()).isNull();
    }

    @Test
    void theOwnerCanSetAndClearTheAgreedPriceAfterwards() throws Exception {
        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isCreated());
        UUID id = theOnlyAppointment().getId();

        owner(put("/api/owner/appointments/" + id + "/agreed-price"), "{\"agreedPriceCents\": 20000}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalCents").value(20000));
        owner(put("/api/owner/appointments/" + id + "/agreed-price"), "{\"agreedPriceCents\": null}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalCents").value(30000));
    }

    // ---- payment modes -------------------------------------------------------------------------------------

    @Test
    void aManualOnlyLinkNeverWaitsForOnlinePaymentAndShowsTheInstructions() throws Exception {
        catalog.update(braids.id(), new ServiceCommand(braids.name(), braids.slug(), null, 60, 30000, 10000, "PLN", "#c2410c", true,
                com.tigtech.misslaura.catalog.domain.SchedulingMode.FLEXIBLE));
        linkRules(presetWith(braids.id(), null, null, null, Set.of(PaymentMode.MANUAL), "Transfer to PL00 1234, title: your name", null, null));

        mvc.perform(get("/api/public/links/" + link.slug()))
                .andExpect(jsonPath("$.paymentModes[0]").value("MANUAL"))
                .andExpect(jsonPath("$.manualPaymentInstructions").value("Transfer to PL00 1234, title: your name"));

        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentMode").value("MANUAL"))
                .andExpect(jsonPath("$.manualPaymentInstructions").value("Transfer to PL00 1234, title: your name"));
    }

    @Test
    void withBothModesTheClientMustChooseOneThatIsOffered() throws Exception {
        linkRules(presetWith(braids.id(), null, null, null, Set.of(PaymentMode.ONLINE, PaymentMode.MANUAL), "Cash is fine", null, null));

        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isBadRequest());
        book(TUESDAY_9, "+48 600 100 200", ", \"paymentMode\": \"MANUAL\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentMode").value("MANUAL"));
    }

    @Test
    void theOwnerMarksAManualBookingAsPaidOnce() throws Exception {
        linkRules(presetWith(braids.id(), null, null, null, Set.of(PaymentMode.MANUAL), "Cash", null, null));
        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isCreated());
        UUID id = theOnlyAppointment().getId();

        owner(post("/api/owner/appointments/" + id + "/mark-paid"), "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.paidCents").value(30000));
        owner(post("/api/owner/appointments/" + id + "/mark-paid"), "").andExpect(status().isConflict());
    }

    @Test
    void anOnlineBookingCannotBeMarkedPaidAsManual() throws Exception {
        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isCreated());

        owner(post("/api/owner/appointments/" + theOnlyAppointment().getId() + "/mark-paid"), "").andExpect(status().isConflict());
    }

    // ---- client prices -------------------------------------------------------------------------------------

    private UUID knownClient(String phone) {
        var client = clients.save(newClient("Ama Mensah", phone));
        clientPrices.replace(client.getId(), List.of(new ClientPriceService.ClientPrice(braids.id(), 22000, 5000)));
        return client.getId();
    }

    private static com.tigtech.misslaura.booking.infrastructure.ClientEntity newClient(String name, String phone) {
        var c = new com.tigtech.misslaura.booking.infrastructure.ClientEntity();
        c.setFullName(name);
        c.setPhone(phone);
        c.setCreatedAt(java.time.Instant.parse("2026-12-01T00:00:00Z"));
        return c;
    }

    @Test
    void aGroupLinkChargesTheGroupsPriceAndDepositEvenWhenHerPhoneMatchesAClient() throws Exception {
        UUID clientId = knownClient("+48600111222");

        book(TUESDAY_9, "+48 600 111 222", "ama@example.com", "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceCents").value(30000))
                .andExpect(jsonPath("$.depositCents").value(0));
        book(TUESDAY_12, "+48 600 999 888", "other@example.com", "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceCents").value(30000));

        assertThat(appointments.findAll()).extracting(AppointmentEntity::getPriceCents).containsOnly(30000);
        assertThat(appointments.findAll()).extracting(AppointmentEntity::getDepositCents).containsOnly(0);
        assertThat(appointments.findAll().stream().filter(a -> a.getClient().getId().equals(clientId))).hasSize(1);
    }

    @Test
    void aMatchByEmailOnAGroupLinkAlsoGetsNoClientPrice() throws Exception {
        var client = newClient("Ama Mensah", "+48600111222");
        client.setEmail("ama@example.com");
        UUID clientId = clients.save(client).getId();
        clientPrices.replace(clientId, List.of(new ClientPriceService.ClientPrice(braids.id(), 22000, 5000)));

        book(TUESDAY_9, "+48 600 555 000", "ama@example.com", "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceCents").value(30000))
                .andExpect(jsonPath("$.depositCents").value(0));

        assertThat(theOnlyAppointment().getClient().getId()).isEqualTo(clientId);
    }

    @Test
    void aGroupLinkUsesTheGroupsPaymentModesAndCancellationRuleNotTheMatchedClients() throws Exception {
        UUID clientId = knownClient("+48600111222");
        owner(put("/api/owner/clients/" + clientId + "/rules"),
                "{\"paymentModes\": [\"MANUAL\"], \"cancellationNoticeHours\": 72, \"showPrices\": false}").andExpect(status().isOk());

        String body = book(TUESDAY_9, "+48 600 111 222", "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentMode").value("ONLINE"))
                .andExpect(jsonPath("$.showPrices").value(true))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.cancelToken");

        mvc.perform(get("/api/public/appointments/" + token))
                .andExpect(jsonPath("$.cancellationNoticeHours").value(24))
                .andExpect(jsonPath("$.showPrices").value(true));
        assertThat(theOnlyAppointment().getClient().getId()).isEqualTo(clientId);
    }

    @Test
    void aGroupLinkStillRefusesAMatchedClientWhoIsBlocked() throws Exception {
        UUID clientId = knownClient("+48600111222");
        clientService.setBookingBlocked(clientId, true);

        book(TUESDAY_9, "+48 600 111 222", "").andExpect(status().isForbidden());
        assertThat(appointments.count()).isZero();
    }

    @Test
    void aPersonalLinkBookingChargesHerOwnPriceAndDepositAndFollowsHerRules() throws Exception {
        UUID clientId = knownClient("+48600111222");
        owner(put("/api/owner/clients/" + clientId + "/rules"), "{\"cancellationNoticeHours\": 72}").andExpect(status().isOk());
        groups.update(group.id(), new GroupCommand(group.name(), group.slug(), group.color(), group.description(), group.priority(),
                group.active(), group.calendarId(), new RuleSet(null, null, null, null, null, ServiceSelection.CLIENT_CHOOSES, null, null)));
        BookingLinkView personal = links.createPersonal(new PersonalLinkCommand(group.id(), clientId, "For Ama", null, 3,
                Set.of(), null, null));

        String body = mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                {"linkSlug": "%s", "serviceId": "%s", "startAt": "%s", "fullName": "Ama Mensah", "phone": "+48 600 111 222"}
                """.formatted(personal.slug(), braids.id(), TUESDAY_9)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceCents").value(22000))
                .andExpect(jsonPath("$.depositCents").value(5000))
                .andReturn().getResponse().getContentAsString();

        assertThat(theOnlyAppointment().getClient().getId()).isEqualTo(clientId);
        mvc.perform(get("/api/public/appointments/" + JsonPath.read(body, "$.cancelToken")))
                .andExpect(jsonPath("$.cancellationNoticeHours").value(72));
    }

    @Test
    void clientPricesApplyOnlyToThePersonalLinkAndOwnerIdentities() {
        UUID clientId = knownClient("+48600111222");
        var client = java.util.Optional.of(clients.findById(clientId).orElseThrow());
        var offered = new com.tigtech.misslaura.catalog.domain.OfferedService(braids, 30000, 0);

        assertThat(clientPrices.apply(offered, client, ClientIdentity.CONTACT_MATCH)).isEqualTo(offered);
        assertThat(clientPrices.apply(offered, client, ClientIdentity.PERSONAL_LINK).priceCents()).isEqualTo(22000);
        assertThat(clientPrices.apply(offered, client, ClientIdentity.OWNER_BOOKING).depositCents()).isEqualTo(5000);
    }

    @Test
    void aPersonalLinkShowsAndChargesTheClientsOwnPrice() throws Exception {
        UUID clientId = knownClient("+48600111222");
        groups.update(group.id(), new GroupCommand(group.name(), group.slug(), group.color(), group.description(), group.priority(),
                group.active(), group.calendarId(), new RuleSet(null, null, null, null, null, ServiceSelection.CLIENT_CHOOSES, null, null)));
        BookingLinkView personal = links.createPersonal(new PersonalLinkCommand(group.id(), clientId, "For Ama", null, 3,
                Set.of(), null, null));

        mvc.perform(get("/api/public/links/" + personal.slug()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services[0].priceCents").value(22000))
                .andExpect(jsonPath("$.services[0].depositCents").value(5000));
    }

    @Test
    void aRecognisedClientOnAGroupLinkIsNeverGivenMoreAvailabilityThanAnAnonymousVisitor() throws Exception {
        UUID clientId = knownClient("+48600111222");
        owner(put("/api/owner/clients/" + clientId + "/rules"), "{\"minNoticeMinutes\": 0}").andExpect(status().isOk());

        String insideTheNoticePeriod = "2027-01-04T08:30:00Z";
        book(insideTheNoticePeriod, "+48 600 999 888", "").andExpect(status().is4xxClientError());
        book(insideTheNoticePeriod, "+48 600 111 222", "").andExpect(status().is4xxClientError());
        assertThat(appointments.count()).isZero();
    }

    @Test
    void theOwnerBookingForAClientUsesHerPriceAndCanAgreeAnotherOne() throws Exception {
        UUID clientId = knownClient("+48600111222");
        owner(post("/api/owner/appointments"), """
                {"groupId": "%s", "serviceId": "%s", "startAt": "%s", "clientId": "%s"}"""
                .formatted(group.id(), braids.id(), TUESDAY_14, clientId))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.priceCents").value(22000));
        owner(post("/api/owner/appointments"), """
                {"groupId": "%s", "serviceId": "%s", "startAt": "%s", "clientId": "%s", "agreedPriceCents": 15000, "paymentMode": "MANUAL"}"""
                .formatted(group.id(), braids.id(), TUESDAY_12, clientId))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.totalCents").value(15000))
                .andExpect(jsonPath("$.paymentMode").value("MANUAL"));
    }

    @Test
    void theClientPricesEndpointReplacesTheWholeList() throws Exception {
        UUID clientId = knownClient("+48600111222");

        owner(get("/api/owner/clients/" + clientId + "/prices"), "")
                .andExpect(jsonPath("$.prices[0].priceCents").value(22000));
        owner(put("/api/owner/clients/" + clientId + "/prices"), "{\"prices\": []}").andExpect(jsonPath("$.prices", hasSize(0)));
        owner(put("/api/owner/clients/" + clientId + "/prices"),
                "{\"prices\": [{\"serviceId\": \"%s\", \"priceCents\": 1}, {\"serviceId\": \"%s\", \"priceCents\": 2}]}"
                        .formatted(braids.id(), braids.id())).andExpect(status().isBadRequest());
    }

    // ---- emails --------------------------------------------------------------------------------------------

    @Test
    void theConfirmationEmailCarriesTheAnswersAgreedPriceInstructionsAndTheCancelLink() throws Exception {
        String surveyId = createSurvey("AFTER_TIME");
        String survey = owner(get("/api/owner/surveys/" + surveyId), "").andReturn().getResponse().getContentAsString();
        linkRules(presetWith(braids.id(), true, UUID.fromString(surveyId), null, Set.of(PaymentMode.MANUAL), "Pay cash at the door", null, null));

        book(TUESDAY_9, "+48 600 100 200",
                ", \"agreedPriceCents\": 25000, \"answers\": {\"" + question(survey, "Hair length") + "\": \"Long\"}")
                .andExpect(status().isCreated());
        dispatcher.dispatchDue();

        var toClient = sender.sent.stream().filter(m -> m.to().equals("anna@example.com")).findFirst().orElseThrow();
        assertThat(toClient.text()).contains("Agreed price", "250 zł", "Pay cash at the door", "Hair length: Long", "/cancel/")
                .doesNotContain("null");
        assertThat(toClient.html()).contains("Cancel");
        var toOwner = sender.sent.stream().filter(m -> m.to().equals("laura@example.com")).findFirst().orElseThrow();
        assertThat(toOwner.text()).contains("Hair length: Long");
    }

    @Test
    void theConfirmationUsesTheEditedTextsWithTheirPlaceholdersAndTheWelcomeOnlyOnTheFirstBooking() throws Exception {
        linkRules(presetWith(braids.id(), null, null, null, null, null,
                "Hi {firstName}, see you on {date} at {time} ({linkName}).", "Welcome to the studio!"));

        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isCreated());
        book(TUESDAY_12, "+48 600 100 200", "").andExpect(status().isCreated());
        dispatcher.dispatchDue();

        var confirmations = sender.sent.stream().filter(m -> m.to().equals("anna@example.com")).toList();
        assertThat(confirmations).hasSize(2);
        assertThat(confirmations).allSatisfy(m -> assertThat(m.text()).contains("Hi Anna, see you on", "(braids)".replace("braids", link.name())));
        assertThat(confirmations.stream().filter(m -> m.text().contains("Welcome to the studio!"))).hasSize(1);
    }

    @Test
    void aGroupThatHidesPricesNeverShowsTheCatalogPriceInTheEmail() throws Exception {
        groups.update(group.id(), new GroupCommand(group.name(), group.slug(), group.color(), group.description(), group.priority(),
                group.active(), group.calendarId(), new RuleSet(false, null, null, null, null, null, null, null)));

        book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceCents").value(0))
                .andExpect(jsonPath("$.showPrices").value(false));
        dispatcher.dispatchDue();

        var toClient = sender.sent.stream().filter(m -> m.to().equals("anna@example.com")).findFirst().orElseThrow();
        assertThat(toClient.text()).doesNotContain("300 zł").doesNotContain("PLN");
        var toOwner = sender.sent.stream().filter(m -> m.to().equals("laura@example.com")).findFirst().orElseThrow();
        assertThat(toOwner.text()).contains("300 zł");
    }

    @Test
    void theCancelPageSaysWhichCancellationRuleAppliesToThisBooking() throws Exception {
        groups.update(group.id(), new GroupCommand(group.name(), group.slug(), group.color(), group.description(), group.priority(),
                group.active(), group.calendarId(), new RuleSet(null, null, null, 48, null, null, null, null)));
        String body = book(TUESDAY_9, "+48 600 100 200", "").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.cancelToken");

        mvc.perform(get("/api/public/appointments/" + token))
                .andExpect(jsonPath("$.cancellationNoticeHours").value(48))
                .andExpect(jsonPath("$.linkName").value(link.name()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void businessDefaultsApplyUntilAGroupOrLinkOverridesThem() throws Exception {
        String current = owner(get("/api/owner/settings"), "").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        java.util.Map<String, Object> body = new com.fasterxml.jackson.databind.ObjectMapper().readValue(current, java.util.Map.class);
        body.put("askAgreedPrice", true);
        body.put("paymentModes", List.of("MANUAL"));
        body.put("manualPaymentInstructions", "Default instructions");
        owner(put("/api/owner/settings"), new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(body)).andExpect(status().isOk());

        mvc.perform(get("/api/public/links/" + link.slug()))
                .andExpect(jsonPath("$.askAgreedPrice").value(true))
                .andExpect(jsonPath("$.manualPaymentInstructions").value("Default instructions"));

        linkRules(presetWith(braids.id(), false, null, null, Set.of(PaymentMode.ONLINE), null, null, null));
        mvc.perform(get("/api/public/links/" + link.slug()))
                .andExpect(jsonPath("$.askAgreedPrice").value(false))
                .andExpect(jsonPath("$.paymentModes[0]").value("ONLINE"))
                .andExpect(jsonPath("$.manualPaymentInstructions").doesNotExist());
    }
}
