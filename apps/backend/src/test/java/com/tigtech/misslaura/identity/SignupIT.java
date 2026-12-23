package com.tigtech.misslaura.identity;

import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.notifications.application.RecordingEmailSender;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A business asks to join from the public page; the admin approves it, which makes the business and sends the invitation. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class})
class SignupIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    RecordingEmailSender email;

    @BeforeEach
    void reset() {
        email.reset();
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String ask(String address, String type, String language) throws Exception {
        mvc.perform(json(post("/api/public/signups"), """
                {"name": "Ricardo Costa", "businessName": "RC Training", "businessType": "%s", "email": "%s", "language": "%s",
                 "message": "Personal trainer in Poznań"}""".formatted(type, address, language))).andExpect(status().isNoContent());
        return address;
    }

    @Test
    void theRequestIsThankedInTheLanguageAndTheAdminIsTold() throws Exception {
        String address = ask("rc-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com", "coaching", "pl");
        assertThat(email.sent).hasSize(2);
        assertThat(email.sent.get(0).to()).isEqualTo(address);
        assertThat(email.sent.get(0).subject()).startsWith("Otrzymaliśmy");
        assertThat(email.sent.get(0).text()).contains("Dziękujemy, Ricardo").doesNotContain("Costa");
        assertThat(email.sent.get(1).to()).isEqualTo("admin@example.com");
        assertThat(email.sent.get(1).text()).contains("RC Training").contains(address).contains("/admin");
    }

    @Test
    void onlyAdminsSeeAndAnswerRequests() throws Exception {
        mvc.perform(get("/api/admin/signups").with(Users.owner())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/signups")).andExpect(status().isUnauthorized());
    }

    @Test
    void approvingMakesTheBusinessAndSendsTheInvitationInTheirLanguage() throws Exception {
        String address = ask("ok-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com", "massage", "pt");
        email.reset();
        String body = mvc.perform(get("/api/admin/signups").with(Users.admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].email", hasItem(address)))
                .andReturn().getResponse().getContentAsString();
        String id = body.replaceAll("(?s).*\\{\"id\":\"([0-9a-f-]+)\",[^}]*\"email\":\"" + address.replace(".", "\\.") + "\".*", "$1");

        String slug = "rc-" + UUID.randomUUID().toString().substring(0, 6);
        mvc.perform(json(post("/api/admin/signups/" + id + "/approve").with(Users.admin()), """
                {"slug": "%s"}""".formatted(slug))).andExpect(status().isOk()).andExpect(jsonPath("$.slug").value(slug));
        assertThat(email.sent).hasSize(1);
        assertThat(email.sent.get(0).to()).isEqualTo(address);
        assertThat(email.sent.get(0).subject()).startsWith("Boas-vindas");

        mvc.perform(get("/api/admin/signups").with(Users.admin())).andExpect(jsonPath("$[*].email", not(hasItem(address))));
        mvc.perform(json(post("/api/admin/signups/" + id + "/approve").with(Users.admin()), """
                {"slug": "%s-2"}""".formatted(slug))).andExpect(status().isConflict());
    }

    @Test
    void badOrFloodingRequestsAreNotStored() throws Exception {
        mvc.perform(json(post("/api/public/signups"), """
                {"name": "X", "businessName": "Y", "businessType": "spaceships", "email": "x@example.com", "language": "en"}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/public/signups"), """
                {"name": "X", "businessName": "Y", "businessType": "nails", "email": "not-an-email", "language": "en"}"""))
                .andExpect(status().isBadRequest());
        // The hidden field a person never fills in.
        mvc.perform(json(post("/api/public/signups"), """
                {"name": "Bot", "businessName": "Bot", "businessType": "nails", "email": "bot@example.com", "language": "en", "website": "http://spam"}"""))
                .andExpect(status().isNoContent());
        assertThat(email.sent).isEmpty();

        String address = "many-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
        for (int i = 0; i < 5; i++) {
            ask(address, "nails", "en");
        }
        assertThat(email.sent.stream().filter(m -> m.to().equals(address)).count()).isEqualTo(3);
    }
}
