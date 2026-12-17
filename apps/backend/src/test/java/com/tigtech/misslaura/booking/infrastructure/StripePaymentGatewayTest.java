package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.PaymentException;
import com.tigtech.misslaura.booking.domain.PaymentGateway.CheckoutRequest;
import com.tigtech.misslaura.booking.domain.PaymentGateway.WebhookType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class StripePaymentGatewayTest {

    private static final String SECRET = "whsec_test";
    private static final Instant NOW = Instant.parse("2027-01-04T07:00:00Z");

    private MockRestServiceServer server;
    private StripePaymentGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new StripePaymentGateway(builder, "https://api.stripe.test", "sk_test_key", SECRET);
    }

    private static String signature(String payload, Instant at) throws Exception {
        long t = at.getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "t=" + t + ",v1=" + HexFormat.of().formatHex(mac.doFinal((t + "." + payload).getBytes(StandardCharsets.UTF_8)));
    }

    private static final String COMPLETED = """
            {"id":"evt_1","type":"checkout.session.completed","data":{"object":{"id":"cs_1","payment_status":"paid","amount_total":10000}}}""";

    @Test
    void opensACheckoutWithTheDepositAsTheOnlyLine() {
        UUID id = UUID.randomUUID();
        server.expect(requestTo("https://api.stripe.test/v1/checkout/sessions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer sk_test_key"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(containsString("mode=payment")))
                .andExpect(content().string(containsString("line_items%5B0%5D%5Bprice_data%5D%5Bunit_amount%5D=10000")))
                .andExpect(content().string(containsString("line_items%5B0%5D%5Bprice_data%5D%5Bcurrency%5D=pln")))
                .andExpect(content().string(containsString("client_reference_id=" + id)))
                .andExpect(content().string(containsString("customer_email=anna%40example.com")))
                .andExpect(content().string(containsString("expires_at=" + NOW.plusSeconds(1860).getEpochSecond())))
                .andRespond(withSuccess("{\"id\":\"cs_1\",\"url\":\"https://checkout.stripe.test/c/pay/cs_1\"}", MediaType.APPLICATION_JSON));

        var session = gateway.createCheckout(new CheckoutRequest(id, 10000, "PLN", "Deposit: Braids", "anna@example.com",
                "https://laura.example/booking/t?paid=1", "https://laura.example/booking/t", NOW.plusSeconds(1860)));

        assertThat(session.id()).isEqualTo("cs_1");
        assertThat(session.url()).isEqualTo("https://checkout.stripe.test/c/pay/cs_1");
        server.verify();
    }

    @Test
    void aRefusedCheckoutBecomesAPaymentException() {
        server.expect(requestTo("https://api.stripe.test/v1/checkout/sessions")).andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{}"));

        assertThatThrownBy(() -> gateway.createCheckout(new CheckoutRequest(UUID.randomUUID(), 100, "PLN", "x", null, "s", "c", NOW)))
                .isInstanceOf(PaymentException.class);
    }

    @Test
    void readsTheStateOfACheckout() {
        server.expect(requestTo("https://api.stripe.test/v1/checkout/sessions/cs_1"))
                .andRespond(withSuccess("{\"id\":\"cs_1\",\"status\":\"complete\",\"payment_status\":\"paid\",\"amount_total\":10000}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.stripe.test/v1/checkout/sessions/cs_2"))
                .andRespond(withSuccess("{\"id\":\"cs_2\",\"status\":\"expired\",\"payment_status\":\"unpaid\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.stripe.test/v1/checkout/sessions/cs_3")).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(gateway.fetch("cs_1")).get().satisfies(s -> {
            assertThat(s.paid()).isTrue();
            assertThat(s.amountCents()).isEqualTo(10000);
        });
        assertThat(gateway.fetch("cs_2")).get().satisfies(s -> assertThat(s.expired()).isTrue());
        assertThat(gateway.fetch("cs_3")).isEmpty();
    }

    @Test
    void closesACheckoutAndIgnoresAnswersThatSayItIsAlreadyClosed() {
        server.expect(requestTo("https://api.stripe.test/v1/checkout/sessions/cs_1/expire"))
                .andExpect(method(HttpMethod.POST)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.stripe.test/v1/checkout/sessions/cs_2/expire")).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        gateway.expire("cs_1");
        gateway.expire("cs_2");

        server.verify();
    }

    @Test
    void aSignedPaidWebhookIsAccepted() throws Exception {
        var event = gateway.parseWebhook(COMPLETED, signature(COMPLETED, NOW), NOW);

        assertThat(event.type()).isEqualTo(WebhookType.PAID);
        assertThat(event.sessionId()).isEqualTo("cs_1");
        assertThat(event.amountCents()).isEqualTo(10000);
    }

    @Test
    void anUnpaidCompletionIsIgnoredAndAnExpiryIsReported() throws Exception {
        String unpaid = COMPLETED.replace("\"paid\"", "\"unpaid\"");
        String expired = "{\"type\":\"checkout.session.expired\",\"data\":{\"object\":{\"id\":\"cs_9\"}}}";

        assertThat(gateway.parseWebhook(unpaid, signature(unpaid, NOW), NOW).type()).isEqualTo(WebhookType.IGNORED);
        assertThat(gateway.parseWebhook(expired, signature(expired, NOW), NOW).type()).isEqualTo(WebhookType.EXPIRED);
    }

    @Test
    void aTamperedOrUnsignedWebhookIsRefused() throws Exception {
        String signature = signature(COMPLETED, NOW);

        assertThatThrownBy(() -> gateway.parseWebhook(COMPLETED.replace("10000", "1"), signature, NOW)).isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> gateway.parseWebhook(COMPLETED, null, NOW)).isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> gateway.parseWebhook(COMPLETED, "t=1,v1=zz", NOW)).isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> gateway.parseWebhook(COMPLETED, "garbage", NOW)).isInstanceOf(PaymentException.class);
    }

    @Test
    void anOldSignatureIsRefusedEvenWhenItIsCorrect() throws Exception {
        String old = signature(COMPLETED, NOW.minusSeconds(600));

        assertThatThrownBy(() -> gateway.parseWebhook(COMPLETED, old, NOW)).hasMessageContaining("too old");
    }

    @Test
    void withoutAWebhookSecretNothingIsTrusted() throws Exception {
        var open = new StripePaymentGateway(RestClient.builder(), "https://api.stripe.test", "sk", "");

        assertThatThrownBy(() -> open.parseWebhook(COMPLETED, signature(COMPLETED, NOW), NOW)).isInstanceOf(PaymentException.class);
    }
}
