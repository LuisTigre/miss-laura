package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.SmsMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SmsApiSenderTest {

    private static final SmsMessage SMS = new SmsMessage("+48511222333", "Hello Anna");

    private MockRestServiceServer server;
    private SmsApiSender sender;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        sender = new SmsApiSender(builder, "https://api.smsapi.test", "sms_secret", "MissLaura");
    }

    @Test
    void postsTheFormToSmsApiWithTheTokenAndNoPlusInTheNumber() {
        server.expect(requestTo("https://api.smsapi.test/sms.do"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer sms_secret"))
                .andExpect(content().formDataContains(java.util.Map.of("to", "48511222333", "message", "Hello Anna", "from", "MissLaura", "format", "json")))
                .andRespond(withSuccess("{\"count\":1,\"list\":[{\"id\":\"1\"}]}", MediaType.APPLICATION_JSON));

        sender.send(SMS);

        server.verify();
        assertThat(sender.configured()).isTrue();
    }

    @Test
    void theSenderNameIsLeftOutWhenNotSet() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer plain = MockRestServiceServer.bindTo(builder).build();
        plain.expect(requestTo("https://api.smsapi.test/sms.do"))
                .andExpect(request -> assertThat(request.getBody().toString()).doesNotContain("from="))
                .andRespond(withSuccess("{\"count\":1}", MediaType.APPLICATION_JSON));

        new SmsApiSender(builder, "https://api.smsapi.test", "sms_secret", "").send(SMS);

        plain.verify();
    }

    @Test
    void anErrorInsideAnOkAnswerIsAPermanentFailure() {
        server.expect(requestTo("https://api.smsapi.test/sms.do"))
                .andRespond(withSuccess("{\"error\":13,\"message\":\"No correct phone numbers\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> sender.send(SMS)).isInstanceOfSatisfying(DeliveryException.class, e -> {
            assertThat(e.permanent()).isTrue();
            assertThat(e.getMessage()).contains("13").contains("No correct phone numbers");
        });
    }

    @Test
    void smsApiTroubleOnItsSideIsTriedAgainLater() {
        server.expect(requestTo("https://api.smsapi.test/sms.do"))
                .andRespond(withSuccess("{\"error\":999,\"message\":\"Internal error\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> sender.send(SMS)).isInstanceOfSatisfying(DeliveryException.class, e -> assertThat(e.permanent()).isFalse());
    }

    @Test
    void aBadTokenIsPermanentButRateLimitsAndServerErrorsAreNot() {
        server.expect(requestTo("https://api.smsapi.test/sms.do")).andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("{\"error\":101}"));
        server.expect(requestTo("https://api.smsapi.test/sms.do")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo("https://api.smsapi.test/sms.do")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> sender.send(SMS)).isInstanceOfSatisfying(DeliveryException.class, e -> assertThat(e.permanent()).isTrue());
        assertThatThrownBy(() -> sender.send(SMS)).isInstanceOfSatisfying(DeliveryException.class, e -> assertThat(e.permanent()).isFalse());
        assertThatThrownBy(() -> sender.send(SMS)).isInstanceOfSatisfying(DeliveryException.class, e -> assertThat(e.permanent()).isFalse());
    }

    @Test
    void anUnreadableAnswerIsNotTreatedAsDelivered() {
        server.expect(requestTo("https://api.smsapi.test/sms.do")).andRespond(withSuccess("<html>oops</html>", MediaType.TEXT_HTML));

        assertThatThrownBy(() -> sender.send(SMS)).isInstanceOf(DeliveryException.class);
    }
}
