package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.EmailMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ResendEmailSenderTest {

    private static final EmailMessage MAIL = new EmailMessage("anna@example.com", "Hello", "<p>Hi</p>", "Hi", "laura@example.com");

    private MockRestServiceServer server;
    private ResendEmailSender sender;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        sender = new ResendEmailSender(builder, "https://api.resend.test", "re_secret", "Miss Laura <laura@example.com>");
    }

    @Test
    void postsTheMessageToResendWithTheApiKey() {
        server.expect(requestTo("https://api.resend.test/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer re_secret"))
                .andExpect(jsonPath("$.from").value("Miss Laura <laura@example.com>"))
                .andExpect(jsonPath("$.to[0]").value("anna@example.com"))
                .andExpect(jsonPath("$.subject").value("Hello"))
                .andExpect(jsonPath("$.html").value("<p>Hi</p>"))
                .andExpect(jsonPath("$.text").value("Hi"))
                .andExpect(jsonPath("$.reply_to").value("laura@example.com"))
                .andRespond(withSuccess("{\"id\":\"abc\"}", MediaType.APPLICATION_JSON));

        sender.send(MAIL);

        server.verify();
        assertThat(sender.configured()).isTrue();
    }

    @Test
    void aRejectedMessageIsAPermanentFailure() {
        server.expect(requestTo("https://api.resend.test/emails"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY).body("{\"message\":\"Invalid `to` field\"}").contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> sender.send(MAIL))
                .isInstanceOfSatisfying(DeliveryException.class, e -> {
                    assertThat(e.permanent()).isTrue();
                    assertThat(e.getMessage()).contains("422").contains("Invalid");
                });
    }

    @Test
    void rateLimitsAndServerErrorsAreTriedAgainLater() {
        server.expect(requestTo("https://api.resend.test/emails")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo("https://api.resend.test/emails")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> sender.send(MAIL)).isInstanceOfSatisfying(DeliveryException.class, e -> assertThat(e.permanent()).isFalse());
        assertThatThrownBy(() -> sender.send(MAIL)).isInstanceOfSatisfying(DeliveryException.class, e -> assertThat(e.permanent()).isFalse());
    }

    @Test
    void theReplyToIsLeftOutWhenThereIsNone() {
        server.expect(requestTo("https://api.resend.test/emails"))
                .andExpect(jsonPath("$.reply_to").doesNotExist())
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        sender.send(new EmailMessage("anna@example.com", "Hello", "<p>Hi</p>", "Hi", null));

        server.verify();
    }
}
