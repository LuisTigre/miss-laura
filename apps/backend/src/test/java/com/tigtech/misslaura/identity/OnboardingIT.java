package com.tigtech.misslaura.identity;

import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.identity.application.AuthAccounts;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.notifications.application.RecordingEmailSender;
import com.tigtech.misslaura.notifications.domain.EmailMessage;
import com.tigtech.misslaura.support.TestClockConfig;
import com.tigtech.misslaura.support.Users;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A new owner's first steps: the welcome email in her language, her own password, and a new one when she forgets it. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class, OnboardingIT.Accounts.class})
class OnboardingIT {

    private static final Pattern INVITE = Pattern.compile("/invite/([A-Za-z0-9_-]+)");

    @TestConfiguration
    static class Accounts {
        @Bean
        @Primary
        FakeAuthAccounts fakeAuthAccounts() {
            return new FakeAuthAccounts();
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    RecordingEmailSender email;
    @Autowired
    FakeAuthAccounts accounts;
    @Autowired
    AuthAccounts used;

    @BeforeEach
    void reset() {
        email.reset();
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String invite(String ownerEmail, String language) throws Exception {
        String slug = "salon-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(json(post("/api/admin/tenants").with(Users.admin()), """
                        {"name": "Salon Ola", "slug": "%s", "ownerEmail": "%s", "language": "%s"}""".formatted(slug, ownerEmail, language)))
                .andExpect(status().isCreated());
        assertThat(email.sent).hasSize(1);
        Matcher m = INVITE.matcher(email.sent.get(0).text());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void theWelcomeEmailAndFirstScreenAreInTheOwnersLanguage() throws Exception {
        String ownerEmail = "ola-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
        String token = invite(ownerEmail, "pl");
        EmailMessage welcome = email.sent.get(0);
        assertThat(welcome.subject()).startsWith("Witamy w").contains("Salon Ola");
        assertThat(welcome.text()).contains("Wybierz hasło").contains(ownerEmail);
        assertThat(welcome.html()).contains("/invite/" + token);

        mvc.perform(get("/api/public/invites/" + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("pl"))
                .andExpect(jsonPath("$.email").value(ownerEmail));
    }

    @Test
    void anUnknownLanguageGivesEnglish() throws Exception {
        invite("en-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com", "de");
        assertThat(email.sent.get(0).subject()).startsWith("Welcome to");
    }

    @Test
    void theOwnerChoosesHerPasswordAndRunsTheBusiness() throws Exception {
        assertThat(used).isSameAs(accounts);
        String ownerEmail = "pw-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
        String token = invite(ownerEmail, "pt");
        assertThat(email.sent.get(0).subject()).startsWith("Boas-vindas");

        mvc.perform(json(post("/api/public/invites/" + token + "/password"), """
                {"password": "short"}""")).andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/public/invites/" + token + "/password"), """
                {"password": "a-long-secret"}""")).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(ownerEmail));
        assertThat(accounts.passwords).containsEntry(ownerEmail, "a-long-secret");

        // The invitation works once.
        mvc.perform(json(post("/api/public/invites/" + token + "/password"), """
                {"password": "another-secret"}""")).andExpect(status().isNotFound());
    }

    @Test
    void anExistingAccountMustSignInInstead() throws Exception {
        String ownerEmail = "has-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
        accounts.passwords.put(ownerEmail, "already-there");
        String token = invite(ownerEmail, "en");
        mvc.perform(json(post("/api/public/invites/" + token + "/password"), """
                {"password": "a-long-secret"}""")).andExpect(status().isConflict());
        assertThat(accounts.passwords).containsEntry(ownerEmail, "already-there");
        // She can still accept it by signing in with that account.
        mvc.perform(post("/api/invites/" + token + "/accept").with(Users.signedIn(UUID.randomUUID().toString(), ownerEmail)))
                .andExpect(status().isOk());
    }

    @Test
    void forgottenPasswordSendsALinkInTheChosenLanguageOnlyForRealAccounts() throws Exception {
        String known = "reset-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
        accounts.passwords.put(known, "old-secret");

        mvc.perform(json(post("/api/public/password-reset"), """
                {"email": "nobody-%s@example.com", "language": "pl"}""".formatted(UUID.randomUUID()))).andExpect(status().isNoContent());
        assertThat(email.sent).isEmpty();

        mvc.perform(json(post("/api/public/password-reset"), """
                {"email": "%s", "language": "pt"}""".formatted(known.toUpperCase()))).andExpect(status().isNoContent());
        assertThat(email.sent).hasSize(1);
        assertThat(email.sent.get(0).to()).isEqualTo(known);
        assertThat(email.sent.get(0).subject()).contains("nova palavra-passe");
        assertThat(email.sent.get(0).text()).contains("/reset-password?code=").contains("&lang=pt");

        // At most one email a minute to the same address.
        mvc.perform(json(post("/api/public/password-reset"), """
                {"email": "%s", "language": "pt"}""".formatted(known))).andExpect(status().isNoContent());
        assertThat(email.sent).hasSize(1);

        mvc.perform(json(post("/api/public/password-reset"), """
                {"email": "not-an-email", "language": "pt"}""")).andExpect(status().isBadRequest());
    }
}
