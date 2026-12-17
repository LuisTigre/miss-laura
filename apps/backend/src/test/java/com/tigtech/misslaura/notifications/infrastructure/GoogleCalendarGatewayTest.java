package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.CalendarEvent;
import com.tigtech.misslaura.notifications.domain.DeliveryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GoogleCalendarGatewayTest {

    private static final String TOKEN_URI = "https://oauth2.example/token";
    private static final String EVENTS = "https://calendar.example/calendar/v3/calendars/laura%40example.com/events";
    private static final String TOKEN_ANSWER = "{\"access_token\":\"ya29.token\",\"expires_in\":3600,\"token_type\":\"Bearer\"}";
    private static final CalendarEvent EVENT = new CalendarEvent(UUID.randomUUID(), "Braids · Anna", "Client: Anna",
            Instant.parse("2027-01-05T08:00:00Z"), Instant.parse("2027-01-05T10:00:00Z"), ZoneId.of("Europe/Warsaw"));

    private final JsonMapper json = JsonMapper.builder().build();
    private MockRestServiceServer server;
    private GoogleCalendarGateway gateway;
    private MutableNow now;

    private static final class MutableNow extends java.time.Clock {
        Instant instant = Instant.parse("2027-01-04T07:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public java.time.Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        now = new MutableNow();
        gateway = new GoogleCalendarGateway(builder, "https://calendar.example", GoogleServiceAccount.parse(GoogleTestKeys.json(TOKEN_URI)), "laura@example.com", now);
    }

    private void expectToken() {
        server.expect(once(), requestTo(TOKEN_URI))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> {
                    String body = ((org.springframework.mock.http.client.MockClientHttpRequest) request).getBodyAsString();
                    assertThat(body).contains("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer");
                    String jwt = body.substring(body.indexOf("assertion=") + "assertion=".length());
                    try {
                        verifyAssertion(jwt);
                    } catch (java.security.GeneralSecurityException e) {
                        throw new AssertionError(e);
                    }
                })
                .andRespond(withSuccess(TOKEN_ANSWER, MediaType.APPLICATION_JSON));
    }

    private void verifyAssertion(String jwt) throws java.security.GeneralSecurityException {
        String[] parts = jwt.split("\\.");
        assertThat(parts).hasSize(3);
        JsonNode header = json.readTree(Base64.getUrlDecoder().decode(parts[0]));
        JsonNode claims = json.readTree(Base64.getUrlDecoder().decode(parts[1]));
        assertThat(header.path("alg").asString()).isEqualTo("RS256");
        assertThat(claims.path("iss").asString()).isEqualTo(GoogleTestKeys.CLIENT_EMAIL);
        assertThat(claims.path("aud").asString()).isEqualTo(TOKEN_URI);
        assertThat(claims.path("scope").asString()).contains("auth/calendar.events");
        assertThat(claims.path("exp").asLong() - claims.path("iat").asLong()).isEqualTo(3600);
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(GoogleTestKeys.PAIR.getPublic());
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(verifier.verify(Base64.getUrlDecoder().decode(parts[2]))).isTrue();
    }

    @Test
    void createsAnEventWithTheBearerTokenAndTheLocalTime() {
        expectToken();
        server.expect(requestTo(EVENTS))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer ya29.token"))
                .andExpect(jsonPath("$.summary").value("Braids · Anna"))
                .andExpect(jsonPath("$.description").value("Client: Anna"))
                .andExpect(jsonPath("$.start.dateTime").value("2027-01-05T09:00:00+01:00"))
                .andExpect(jsonPath("$.start.timeZone").value("Europe/Warsaw"))
                .andExpect(jsonPath("$.end.dateTime").value("2027-01-05T11:00:00+01:00"))
                .andExpect(jsonPath("$.extendedProperties.private.appointmentId").value(EVENT.appointmentId().toString()))
                .andRespond(withSuccess("{\"id\":\"evt123\"}", MediaType.APPLICATION_JSON));

        assertThat(gateway.upsert(null, EVENT)).isEqualTo("evt123");

        server.verify();
    }

    @Test
    void updatesAnExistingEventAndReusesTheTokenUntilItExpires() {
        expectToken();
        server.expect(requestTo(EVENTS)).andRespond(withSuccess("{\"id\":\"evt123\"}", MediaType.APPLICATION_JSON));
        CalendarEvent longer = new CalendarEvent(EVENT.appointmentId(), EVENT.summary(), EVENT.description(),
                EVENT.startAt(), Instant.parse("2027-01-05T11:00:00Z"), EVENT.zone());
        server.expect(requestTo(EVENTS + "/evt123"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(header("Authorization", "Bearer ya29.token"))
                .andExpect(jsonPath("$.start.dateTime").value("2027-01-05T09:00:00+01:00"))
                .andExpect(jsonPath("$.end.dateTime").value("2027-01-05T12:00:00+01:00"))
                .andRespond(withSuccess("{\"id\":\"evt123\"}", MediaType.APPLICATION_JSON));

        String id = gateway.upsert(null, EVENT);
        assertThat(gateway.upsert(id, longer)).isEqualTo("evt123");

        server.verify();
    }

    @Test
    void anEventDeletedInGoogleIsCreatedAgain() {
        expectToken();
        server.expect(requestTo(EVENTS + "/gone")).andExpect(method(HttpMethod.PATCH)).andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo(EVENTS)).andExpect(method(HttpMethod.POST)).andRespond(withSuccess("{\"id\":\"fresh\"}", MediaType.APPLICATION_JSON));

        assertThat(gateway.upsert("gone", EVENT)).isEqualTo("fresh");

        server.verify();
    }

    @Test
    void deletingAnEventThatIsAlreadyGoneIsFine() {
        expectToken();
        server.expect(requestTo(EVENTS + "/evt1")).andExpect(method(HttpMethod.DELETE)).andRespond(withStatus(HttpStatus.NO_CONTENT));
        server.expect(requestTo(EVENTS + "/evt2")).andExpect(method(HttpMethod.DELETE)).andRespond(withStatus(HttpStatus.GONE));

        gateway.delete("evt1");
        gateway.delete("evt2");

        server.verify();
    }

    @Test
    void aNewTokenIsRequestedOnceTheOldOneIsAboutToExpire() {
        expectToken();
        server.expect(requestTo(EVENTS + "/a")).andRespond(withStatus(HttpStatus.NO_CONTENT));
        expectToken();
        server.expect(requestTo(EVENTS + "/b")).andRespond(withStatus(HttpStatus.NO_CONTENT));

        gateway.delete("a");
        now.instant = now.instant.plusSeconds(3600 - 30);
        gateway.delete("b");

        server.verify();
    }

    @Test
    void aCalendarThatIsNotSharedIsAPermanentFailureWithAHint() {
        expectToken();
        server.expect(requestTo(EVENTS)).andRespond(withStatus(HttpStatus.FORBIDDEN).body("{\"error\":{\"message\":\"Forbidden\"}}").contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> gateway.upsert(null, EVENT)).isInstanceOfSatisfying(DeliveryException.class, e -> {
            assertThat(e.permanent()).isTrue();
            assertThat(e.getMessage()).contains("403").contains(GoogleTestKeys.CLIENT_EMAIL);
        });
    }

    @Test
    void googleTroubleAndAnExpiredTokenAreTriedAgainLater() {
        expectToken();
        server.expect(requestTo(EVENTS)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(EVENTS)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo(EVENTS)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> gateway.upsert(null, EVENT)).isInstanceOfSatisfying(DeliveryException.class, e -> assertThat(e.permanent()).isFalse());
        }
    }

    @Test
    void aRefusedServiceAccountIsPermanent() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{\"error\":\"invalid_grant\"}").contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> gateway.upsert(null, EVENT)).isInstanceOfSatisfying(DeliveryException.class, e -> {
            assertThat(e.permanent()).isTrue();
            assertThat(e.getMessage()).contains("invalid_grant");
        });
    }

    @Test
    void checkReturnsTheCalendarNameOrExplainsWhatToShare() {
        expectToken();
        server.expect(requestTo("https://calendar.example/calendar/v3/calendars/laura%40example.com"))
                .andRespond(withSuccess("{\"summary\":\"Laura\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://calendar.example/calendar/v3/calendars/laura%40example.com")).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(gateway.check()).isEqualTo("Laura");
        assertThatThrownBy(gateway::check).hasMessageContaining("Share it with " + GoogleTestKeys.CLIENT_EMAIL);
        assertThat(gateway.serviceAccountEmail()).isEqualTo(GoogleTestKeys.CLIENT_EMAIL);
        assertThat(gateway.calendarId()).isEqualTo("laura@example.com");
    }
}
