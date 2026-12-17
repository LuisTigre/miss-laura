package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.application.FakePaymentGateway;
import com.tigtech.misslaura.booking.application.PaymentService;
import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.PaymentGateway.CheckoutState;
import com.tigtech.misslaura.booking.domain.PaymentStatus;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.PaymentEntity;
import com.tigtech.misslaura.booking.infrastructure.PaymentRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.notifications.infrastructure.NotificationRepository;
import com.tigtech.misslaura.support.BookingFixture;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Braids cost 300 zł with a 100 zł deposit. "Now" is Monday 2027-01-04 08:00 Warsaw; Tuesday 09:00 Warsaw is 08:00Z. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, PaymentTestConfig.class, NotificationTestConfig.class, BookingFixture.class})
@Transactional
class PaymentFlowIT {

    private static final String TUESDAY_9 = "2027-01-05T08:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingFixture fixture;
    @Autowired
    AppointmentRepository appointments;
    @Autowired
    AppointmentManagementService management;
    @Autowired
    PaymentRepository payments;
    @Autowired
    PaymentService paymentService;
    @Autowired
    NotificationRepository notifications;
    @Autowired
    FakePaymentGateway gateway;
    @Autowired
    MutableClock clock;

    private ServiceView braids;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        gateway.reset();
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, 10000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        fixture.openWeek(week);
    }

    private ResultActions book(String startAt, String email) throws Exception {
        return mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                {"linkSlug": "braids", "startAt": "%s", "fullName": "Anna Kowalska", "phone": "+48 600 100 200", "email": "%s"}
                """.formatted(startAt, email)));
    }

    private String bookAndGetToken(String startAt) throws Exception {
        String body = book(startAt, "anna@example.com").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"cancelToken\":\"([^\"]+)\".*", "$1");
    }

    private void webhook(String body, String signature) throws Exception {
        mvc.perform(post("/api/public/payments/stripe/webhook").contentType(MediaType.TEXT_PLAIN).header("Stripe-Signature", signature).content(body))
                .andExpect(status().isOk());
    }

    @Test
    void withOnlinePaymentsABookingWithADepositWaitsForPaymentAndHoldsTheTime() throws Exception {
        book(TUESDAY_9, "anna@example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AWAITING_PAYMENT"))
                .andExpect(jsonPath("$.depositCents").value(10000))
                .andExpect(jsonPath("$.paidCents").value(0))
                .andExpect(jsonPath("$.paymentUrl").value("https://checkout.example/pay/cs_test_1"))
                .andExpect(jsonPath("$.paymentExpiresAt").value("2027-01-04T07:30:00Z"));

        assertThat(gateway.checkouts).hasSize(1);
        assertThat(gateway.checkouts.get(0).amountCents()).isEqualTo(10000);
        assertThat(gateway.checkouts.get(0).customerEmail()).isEqualTo("anna@example.com");
        assertThat(gateway.checkouts.get(0).successUrl()).contains("/booking/").endsWith("?paid=1");
        assertThat(notifications.findAll()).isEmpty();
        book(TUESDAY_9, "other@example.com").andExpect(status().isConflict());
        mvc.perform(get("/api/public/availability?link=braids&from=2027-01-05&to=2027-01-05"))
                .andExpect(jsonPath("$.days['2027-01-05']").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(TUESDAY_9))));
    }

    @Test
    void aPaidWebhookConfirmsTheBookingAndSendsTheEmails() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);

        webhook("paid:cs_test_1:10000", "valid");

        mvc.perform(get("/api/public/appointments/" + token))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paidCents").value(10000))
                .andExpect(jsonPath("$.paymentUrl").value(nullValue()));
        assertThat(notifications.findAll()).extracting(n -> n.getKind().name())
                .contains("CLIENT_CONFIRMATION", "CLIENT_REMINDER");
        assertThat(notifications.findAll().stream().filter(n -> n.getKind().name().equals("CLIENT_CONFIRMATION")).findFirst().orElseThrow().getPaidCents())
                .isEqualTo(10000);
        assertThat(payments.findAll()).extracting(PaymentEntity::getStatus).containsExactly(PaymentStatus.PAID);
    }

    @Test
    void theSameWebhookTwiceChangesNothingTheSecondTime() throws Exception {
        bookAndGetToken(TUESDAY_9);

        webhook("paid:cs_test_1:10000", "valid");
        long messages = notifications.count();
        webhook("paid:cs_test_1:10000", "valid");

        assertThat(notifications.count()).isEqualTo(messages);
    }

    @Test
    void aWebhookWithABadSignatureIsRefusedAndChangesNothing() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);

        mvc.perform(post("/api/public/payments/stripe/webhook").contentType(MediaType.TEXT_PLAIN).header("Stripe-Signature", "forged").content("paid:cs_test_1:10000"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/public/payments/stripe/webhook").contentType(MediaType.TEXT_PLAIN).content("paid:cs_test_1:10000"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/public/appointments/" + token)).andExpect(jsonPath("$.status").value("AWAITING_PAYMENT"));
    }

    @Test
    void comingBackFromTheCheckoutCatchesUpEvenIfTheWebhookIsLate() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);
        gateway.states.put("cs_test_1", new CheckoutState(true, false, 10000));

        mvc.perform(get("/api/public/appointments/" + token))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paidCents").value(10000));
    }

    @Test
    void anUnpaidBookingIsReleasedWhenItsHoldRunsOut() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);

        clock.set(TestClockConfig.DEFAULT_NOW.plus(Duration.ofMinutes(29)));
        assertThat(paymentService.releaseExpiredHolds()).isZero();
        clock.set(TestClockConfig.DEFAULT_NOW.plus(Duration.ofMinutes(31)));
        assertThat(paymentService.releaseExpiredHolds()).isEqualTo(1);

        mvc.perform(get("/api/public/appointments/" + token)).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(gateway.expired).containsExactly("cs_test_1");
        assertThat(payments.findAll()).extracting(PaymentEntity::getStatus).containsExactly(PaymentStatus.EXPIRED);
        assertThat(notifications.findAll()).isEmpty();
        book(TUESDAY_9, "other@example.com").andExpect(status().isCreated());
    }

    @Test
    void aHoldThatWasPaidJustInTimeIsNotReleased() throws Exception {
        bookAndGetToken(TUESDAY_9);
        gateway.states.put("cs_test_1", new CheckoutState(true, false, 10000));
        clock.set(TestClockConfig.DEFAULT_NOW.plus(Duration.ofMinutes(31)));

        assertThat(paymentService.releaseExpiredHolds()).isZero();

        assertThat(appointments.findAll().get(0).getStatus()).isEqualTo(AppointmentStatus.CONFIRMED);
    }

    @Test
    void aLatePaymentRestoresTheBookingWhenTheTimeIsStillFree() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);
        clock.set(TestClockConfig.DEFAULT_NOW.plus(Duration.ofMinutes(31)));
        paymentService.releaseExpiredHolds();
        PaymentEntity payment = payments.findAll().get(0);
        payment.setStatus(PaymentStatus.CREATED);

        webhook("paid:cs_test_1:10000", "valid");

        mvc.perform(get("/api/public/appointments/" + token)).andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void aLatePaymentForATimeSomeoneElseTookIsMarkedForRefund() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);
        clock.set(TestClockConfig.DEFAULT_NOW.plus(Duration.ofMinutes(31)));
        paymentService.releaseExpiredHolds();
        book(TUESDAY_9, "other@example.com").andExpect(status().isCreated());
        payments.findAll().get(0).setStatus(PaymentStatus.CREATED);

        webhook("paid:cs_test_1:10000", "valid");

        mvc.perform(get("/api/public/appointments/" + token)).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(payments.findAll().get(0).getStatus()).isEqualTo(PaymentStatus.REFUND_DUE);
    }

    @Test
    void theStripeExpiryWebhookReleasesTheTime() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);

        webhook("expired:cs_test_1", "valid");

        mvc.perform(get("/api/public/appointments/" + token)).andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void aClientCanDropABookingThatIsStillWaitingForPaymentAtAnyTime() throws Exception {
        String token = bookAndGetToken(TUESDAY_9);
        clock.set(Instant.parse("2027-01-05T07:00:00Z"));

        mvc.perform(post("/api/public/appointments/" + token + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(gateway.expired).containsExactly("cs_test_1");
        assertThat(notifications.findAll()).isEmpty();
    }

    @Test
    void ifTheCheckoutCannotBeOpenedTheClientGetsAnErrorAndNoHeldTime() throws Exception {
        gateway.failCheckout = true;

        book(TUESDAY_9, "anna@example.com")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(containsString("could not start the payment")));
    }

    @Test
    void servicesWithoutADepositAreConfirmedStraightAway() throws Exception {
        catalog.create(new ServiceCommand("Take-down", "take-down", null, 60, 8000, 0, "PLN", "#16a34a", true));
        fixture.syncServices(fixture.group());

        mvc.perform(post("/api/public/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                        {"linkSlug": "take-down", "startAt": "%s", "fullName": "Anna", "phone": "+48 600 100 200"}
                        """.formatted(TUESDAY_9)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentUrl").value(nullValue()));
        assertThat(gateway.checkouts).isEmpty();
    }

    @Test
    void withoutAPaymentAccountTheDepositIsNotedAndTheOwnerMarksItPaid() throws Exception {
        gateway.enabled = false;
        String body = book(TUESDAY_9, "anna@example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.depositCents").value(10000))
                .andExpect(jsonPath("$.paidCents").value(0))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("\"paymentUrl\":null");
        String id = appointments.findAll().get(0).getId().toString();

        mvc.perform(post("/api/owner/appointments/" + id + "/deposit-paid").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paidCents").value(10000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(post("/api/owner/appointments/" + id + "/deposit-paid").with(Users.owner())).andExpect(status().isConflict());
    }

    @Test
    void theOwnerMarkingAWaitingBookingPaidConfirmsItAndClosesTheCheckout() throws Exception {
        bookAndGetToken(TUESDAY_9);
        String id = appointments.findAll().get(0).getId().toString();

        mvc.perform(post("/api/owner/appointments/" + id + "/deposit-paid").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paidCents").value(10000));

        assertThat(gateway.expired).containsExactly("cs_test_1");
        assertThat(notifications.findAll()).extracting(n -> n.getKind().name()).contains("CLIENT_CONFIRMATION");
        assertThat(payments.findAll()).extracting(PaymentEntity::getStatus).containsExactlyInAnyOrder(PaymentStatus.EXPIRED, PaymentStatus.PAID);
    }

    @Test
    void theOwnerCanConfirmAWaitingBookingWithoutADepositOrCancelIt() throws Exception {
        bookAndGetToken(TUESDAY_9);
        String id = appointments.findAll().get(0).getId().toString();

        mvc.perform(post("/api/owner/appointments/" + id + "/status").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paidCents").value(0));
        assertThat(gateway.expired).containsExactly("cs_test_1");
        assertThat(notifications.findAll()).extracting(n -> n.getKind().name()).contains("CLIENT_CONFIRMATION");
    }

    @Test
    void cancellingAWaitingBookingAsTheOwnerSendsNoEmail() throws Exception {
        bookAndGetToken(TUESDAY_9);
        String id = appointments.findAll().get(0).getId().toString();

        mvc.perform(post("/api/owner/appointments/" + id + "/cancel").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(notifications.findAll()).isEmpty();
        assertThat(gateway.expired).containsExactly("cs_test_1");
    }

    @Test
    void theOwnerSeesWaitingBookingsInTheCalendarList() throws Exception {
        bookAndGetToken(TUESDAY_9);

        mvc.perform(get("/api/owner/appointments?from=2027-01-04T00:00:00Z&to=2027-01-08T00:00:00Z").with(Users.owner()))
                .andExpect(jsonPath("$[0].status").value("AWAITING_PAYMENT"))
                .andExpect(jsonPath("$[0].depositCents").value(10000))
                .andExpect(jsonPath("$[0].paymentExpiresAt").value("2027-01-04T07:30:00Z"));
    }

    @Test
    void theSiteTellsTheFrontendWhetherDepositsArePaidOnline() throws Exception {
        mvc.perform(get("/api/public/payments/config"))
                .andExpect(jsonPath("$.onlinePayments").value(true))
                .andExpect(jsonPath("$.holdMinutes").value(30));
        gateway.enabled = false;
        mvc.perform(get("/api/public/payments/config")).andExpect(jsonPath("$.onlinePayments").value(false));
    }
}
