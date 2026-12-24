package com.tigtech.misslaura.notifications.api;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.notifications.application.NotificationSettingsService;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.notifications.application.RecordingCalendarGateway;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.GoogleConnectionRepository;
import com.tigtech.misslaura.notifications.infrastructure.GoogleOAuthClient;
import com.tigtech.misslaura.notifications.infrastructure.GoogleOAuthProperties;
import com.tigtech.misslaura.notifications.infrastructure.OwnCalendarFactory;
import com.tigtech.misslaura.identity.infrastructure.DefaultTenantInitializer;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import com.tigtech.misslaura.support.MutableClock;
import com.tigtech.misslaura.support.TestClockConfig;
import com.tigtech.misslaura.support.Users;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** An owner connects their own Google Calendar; Google is replaced by a fake that answers like it. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, GoogleConnectionIT.FakeGoogleConfig.class})
@TestPropertySource(properties = {
        "app.google.oauth.client-id=test-client.apps.googleusercontent.com",
        "app.google.oauth.client-secret=test-secret",
        "app.google.oauth.token-encryption-key=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
        "app.public-url=https://app.example"
})
class GoogleConnectionIT {

    private static final String CALLBACK = "/api/integrations/google/callback";

    /** Answers like Google's OAuth endpoints, and remembers what it was asked. */
    static class FakeGoogle extends GoogleOAuthClient {
        List<String> scopes = List.of("openid", "https://www.googleapis.com/auth/userinfo.email", CALENDAR_SCOPE, CALENDAR_LIST_SCOPE);
        boolean revokedAtGoogle;
        int refreshes;
        final List<String> revoked = new ArrayList<>();

        FakeGoogle(GoogleOAuthProperties properties) {
            super(RestClient.builder(), properties);
        }

        @Override
        public Grant exchange(String code) {
            return new Grant("refresh-" + code, "access-" + code, 3600, "owner@example.com", scopes);
        }

        @Override
        public AccessToken refresh(String refreshToken) {
            refreshes++;
            if (revokedAtGoogle) {
                throw new RevokedException("Google no longer accepts the calendar permission.");
            }
            return new AccessToken("access-again", 3600);
        }

        @Override
        public void revoke(String token) {
            revoked.add(token);
        }

        @Override
        public List<GoogleCalendar> calendars(String accessToken) {
            return List.of(new GoogleCalendar("owner@example.com", "Owner", true), new GoogleCalendar("salon@group.calendar.google.com", "Salon", false));
        }
    }

    @TestConfiguration
    static class FakeGoogleConfig {
        @Bean
        @Primary
        FakeGoogle fakeGoogle(GoogleOAuthProperties properties) {
            return new FakeGoogle(properties);
        }

        /** The business's own calendar records its events like the server's, under its own calendar id. */
        @Bean
        @Primary
        OwnCalendarFactory fakeOwnCalendars() {
            return (calendarId, tokens) -> new RecordingCalendarGateway() {
                @Override
                public String calendarId() {
                    return calendarId;
                }

                @Override
                public String serviceAccountEmail() {
                    return null;
                }

                @Override
                public String check() {
                    tokens.token();
                    return "Own calendar " + calendarId;
                }
            };
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    FakeGoogle google;
    @Autowired
    GoogleConnectionRepository connections;
    @Autowired
    NotificationSettingsService settings;
    @Autowired
    MutableClock clock;

    @BeforeEach
    void reset() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        google.scopes = List.of("openid", GoogleOAuthClient.CALENDAR_SCOPE, GoogleOAuthClient.CALENDAR_LIST_SCOPE);
        google.revokedAtGoogle = false;
        google.revoked.clear();
    }

    @AfterEach
    void forget() throws Exception {
        mvc.perform(delete("/api/owner/integrations/google").with(Users.owner())).andExpect(status().isNoContent());
        TenantContext.run(DefaultTenantInitializer.DEFAULT_ID, () -> {
            NotificationSettings s = settings.get();
            settings.update(new NotificationSettings(s.ownerEmail(), s.emailEnabled(), s.ownerCopyEnabled(), s.reminderEmailEnabled(),
                    s.reminderHours(), s.reminderSmsEnabled(), false, s.reviewRequestEnabled()));
        });
    }

    private String state() throws Exception {
        String body = mvc.perform(post("/api/owner/integrations/google/start").with(Users.owner()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String url = JsonPath.read(body, "$.url");
        var query = UriComponentsBuilder.fromUriString(url).build(true).getQueryParams();
        assertThat(query.getFirst("client_id")).isEqualTo("test-client.apps.googleusercontent.com");
        assertThat(query.getFirst("access_type")).isEqualTo("offline");
        assertThat(java.net.URLDecoder.decode(query.getFirst("scope"), StandardCharsets.UTF_8)).contains(GoogleOAuthClient.CALENDAR_SCOPE);
        assertThat(java.net.URLDecoder.decode(query.getFirst("redirect_uri"), StandardCharsets.UTF_8)).isEqualTo("https://app.example" + CALLBACK);
        return java.net.URLDecoder.decode(query.getFirst("state"), StandardCharsets.UTF_8);
    }

    @Test
    void anOwnerConnectsChoosesACalendarAndDisconnects() throws Exception {
        mvc.perform(get("/api/owner/integrations/google").with(Users.owner()))
                .andExpect(jsonPath("$.available").value(true)).andExpect(jsonPath("$.connected").value(false));

        mvc.perform(get(CALLBACK).param("code", "abc").param("state", state()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://app.example/settings?tab=notifications&google=connected"));

        mvc.perform(get("/api/owner/integrations/google").with(Users.owner()))
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.email").value("owner@example.com"))
                .andExpect(jsonPath("$.calendarId").value("primary"));
        // The refresh token is stored encrypted, never as Google gave it.
        TenantContext.run(DefaultTenantInitializer.DEFAULT_ID, () -> {
            String stored = connections.findFirstBy().orElseThrow().getRefreshToken();
            assertThat(stored).startsWith("v1:").doesNotContain("refresh-abc");
            assertThat(settings.get().calendarSyncEnabled()).isTrue();
        });
        // The business's own calendar now wins over the server's shared one.
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.calendarConfigured").value(true))
                .andExpect(jsonPath("$.calendarId").value("primary"))
                .andExpect(jsonPath("$.serviceAccountEmail").doesNotExist());

        mvc.perform(get("/api/owner/integrations/google/calendars").with(Users.owner()))
                .andExpect(jsonPath("$[1].id").value("salon@group.calendar.google.com"));
        mvc.perform(put("/api/owner/integrations/google/calendar").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"calendarId\": \"salon@group.calendar.google.com\", \"calendarName\": \"Salon\"}"))
                .andExpect(jsonPath("$.calendarName").value("Salon"));
        mvc.perform(post("/api/owner/notifications/calendar/check").with(Users.owner()))
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.message").value("Connected to \"Own calendar salon@group.calendar.google.com\"."));

        mvc.perform(delete("/api/owner/integrations/google").with(Users.owner())).andExpect(status().isNoContent());
        assertThat(google.revoked).containsExactly("refresh-abc");
        mvc.perform(get("/api/owner/integrations/google").with(Users.owner())).andExpect(jsonPath("$.connected").value(false));
        // Back on the server's shared calendar, as before.
        mvc.perform(get("/api/owner/notifications/settings").with(Users.owner()))
                .andExpect(jsonPath("$.serviceAccountEmail").value("sync@miss-laura.iam.gserviceaccount.com"));
    }

    @Test
    void aForgedOrMissingStateAndARefusalConnectNothing() throws Exception {
        String forged = Base64.getUrlEncoder().encodeToString("x".getBytes()) + ".bad";
        mvc.perform(get(CALLBACK).param("code", "abc").param("state", forged))
                .andExpect(header().string("Location", "https://app.example/settings?tab=notifications&google=error&reason=expired"));
        mvc.perform(get(CALLBACK).param("code", "abc"))
                .andExpect(header().string("Location", "https://app.example/settings?tab=notifications&google=error&reason=expired"));
        mvc.perform(get(CALLBACK).param("error", "access_denied").param("state", state()))
                .andExpect(header().string("Location", "https://app.example/settings?tab=notifications&google=error&reason=denied"));

        google.scopes = List.of("openid", "email");
        mvc.perform(get(CALLBACK).param("code", "abc").param("state", state()))
                .andExpect(header().string("Location", "https://app.example/settings?tab=notifications&google=error&reason=calendar_permission"));
        assertThat(google.revoked).containsExactly("refresh-abc");

        mvc.perform(get("/api/owner/integrations/google").with(Users.owner())).andExpect(jsonPath("$.connected").value(false));
    }

    @Test
    void aPermissionGoogleNoLongerAcceptsAsksTheOwnerToReconnect() throws Exception {
        mvc.perform(get(CALLBACK).param("code", "abc").param("state", state())).andExpect(status().isFound());
        clock.set(clock.instant().plusSeconds(2 * 3600)); // the first access token has expired
        google.revokedAtGoogle = true;

        mvc.perform(post("/api/owner/notifications/calendar/check").with(Users.owner()))
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("press Reconnect")));
        mvc.perform(get("/api/owner/integrations/google").with(Users.owner()))
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.needsReconnect").value(true));

        google.revokedAtGoogle = false;
        mvc.perform(get(CALLBACK).param("code", "def").param("state", state())).andExpect(status().isFound());
        mvc.perform(get("/api/owner/integrations/google").with(Users.owner()))
                .andExpect(jsonPath("$.needsReconnect").value(false));
        mvc.perform(post("/api/owner/notifications/calendar/check").with(Users.owner())).andExpect(jsonPath("$.ok").value(true));
    }

    @Test
    void anotherBusinessCannotUseTheState() throws Exception {
        // The state is bound to the business that asked: changing its business id breaks the signature.
        String state = state();
        String tampered = state.replaceFirst("^[0-9a-f-]{36}", "22222222-2222-4222-8222-222222222222");
        mvc.perform(get(CALLBACK).param("code", "abc").param("state", tampered))
                .andExpect(header().string("Location", "https://app.example/settings?tab=notifications&google=error&reason=expired"));
    }
}
