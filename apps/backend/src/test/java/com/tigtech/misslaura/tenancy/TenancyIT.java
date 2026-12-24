package com.tigtech.misslaura.tenancy;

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
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Several businesses on one installation: the admin adds one, its owner accepts the invitation, and neither sees the other's data. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class})
class TenancyIT {

    private static final Pattern INVITE = Pattern.compile("/invite/([A-Za-z0-9_-]+)");

    @Autowired
    MockMvc mvc;
    @Autowired
    RecordingEmailSender email;

    @BeforeEach
    void reset() {
        email.reset();
    }

    private record Business(String slug, String ownerId, String ownerEmail, RequestPostProcessor owner) {
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    /** Adds a business as the admin and accepts its invitation as a new account. */
    private Business newBusiness(String name) throws Exception {
        String slug = "studio-" + UUID.randomUUID().toString().substring(0, 8);
        String ownerEmail = slug + "@example.com";
        mvc.perform(json(post("/api/admin/tenants").with(Users.admin()), """
                        {"name": "%s", "slug": "%s", "ownerEmail": "%s"}""".formatted(name, slug, ownerEmail)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(slug))
                .andExpect(jsonPath("$.invites[0].email").value(ownerEmail));
        assertThat(email.sent).hasSize(1);
        assertThat(email.sent.get(0).to()).isEqualTo(ownerEmail);
        assertThat(email.sent.get(0).subject()).contains(name);
        Matcher m = INVITE.matcher(email.sent.get(0).text());
        assertThat(m.find()).isTrue();
        String token = m.group(1);
        email.reset();

        mvc.perform(get("/api/public/invites/" + token)).andExpect(status().isOk()).andExpect(jsonPath("$.businessName").value(name));
        String ownerId = UUID.randomUUID().toString();
        mvc.perform(post("/api/invites/" + token + "/accept").with(Users.signedIn(ownerId, "someone-else@example.com")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/invites/" + token + "/accept").with(Users.signedIn(ownerId, ownerEmail.toUpperCase())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.businessSlug").value(slug));
        // An invitation works once.
        mvc.perform(post("/api/invites/" + token + "/accept").with(Users.signedIn(ownerId, ownerEmail))).andExpect(status().isNotFound());
        return new Business(slug, ownerId, ownerEmail, Users.signedIn(ownerId, ownerEmail));
    }

    @Test
    void onlyPlatformAdminsManageBusinesses() throws Exception {
        mvc.perform(get("/api/admin/tenants").with(Users.owner())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/tenants").with(Users.customer())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/tenants")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/tenants").with(Users.admin())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].legacy").value(true));
    }

    @Test
    void addressesMustBeFreeAndNotTheAppsOwn() throws Exception {
        mvc.perform(json(post("/api/admin/tenants").with(Users.admin()), """
                {"name": "X", "slug": "admin", "ownerEmail": "x@example.com"}""")).andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/admin/tenants").with(Users.admin()), """
                {"name": "X", "slug": "misslaura", "ownerEmail": "x@example.com"}""")).andExpect(status().isConflict());
        mvc.perform(json(post("/api/admin/tenants").with(Users.admin()), """
                {"name": "X", "slug": "Bad Slug!", "ownerEmail": "x@example.com"}""")).andExpect(status().isBadRequest());
    }

    @Test
    void aNewBusinessStartsReadyAndUnderItsOwnName() throws Exception {
        Business beta = newBusiness("Beta Studio");

        mvc.perform(get("/api/me").with(beta.owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value(true))
                .andExpect(jsonPath("$.admin").value(false))
                .andExpect(jsonPath("$.business.slug").value(beta.slug()));
        mvc.perform(get("/api/owner/settings").with(beta.owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$.businessName").value("Beta Studio"));
        mvc.perform(get("/api/owner/groups").with(beta.owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].defaultGroup").value(true));
        mvc.perform(get("/api/public/business").param("business", beta.slug())).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Beta Studio"))
                .andExpect(jsonPath("$.slug").value(beta.slug()))
                .andExpect(jsonPath("$.legacy").value(false));
        mvc.perform(get("/api/public/business")).andExpect(status().isOk()).andExpect(jsonPath("$.legacy").value(true));
        mvc.perform(get("/api/public/business").param("business", "no-such-business")).andExpect(status().isNotFound());
    }

    @Test
    void businessesNeverSeeEachOthersData() throws Exception {
        String service = """
                {"name": "Braids", "slug": "braids-%s", "description": "d", "durationMinutes": 120, "priceCents": 25000,
                 "currency": "PLN", "color": "#7c3aed", "active": true}""".formatted(UUID.randomUUID().toString().substring(0, 8));
        String lauraService = mvc.perform(json(post("/api/owner/services").with(Users.owner()), service))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()
                .replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        Business beta = newBusiness("Gamma Hair");
        mvc.perform(get("/api/owner/services").with(beta.owner())).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        // The same address for a service is fine in another business.
        mvc.perform(json(post("/api/owner/services").with(beta.owner()), service)).andExpect(status().isCreated());
        mvc.perform(json(put("/api/owner/services/" + lauraService).with(beta.owner()), service)).andExpect(status().isNotFound());
        mvc.perform(get("/api/owner/services").with(Users.owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(lauraService)));
        mvc.perform(get("/api/owner/groups").with(Users.owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", not(hasItem("Gamma Hair"))));
        // Laura's first business keeps answering the old addresses that name no business.
        mvc.perform(get("/api/public/business")).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(not("Gamma Hair")));
    }

    @Test
    void anAccountThatRunsNoBusinessHasNoPanelAndASwitchedOffBusinessIsClosed() throws Exception {
        mvc.perform(get("/api/owner/services").with(Users.signedIn(UUID.randomUUID().toString(), "nobody@example.com")))
                .andExpect(status().isForbidden());

        Business delta = newBusiness("Delta Nails");
        String id = mvc.perform(get("/api/admin/tenants").with(Users.admin())).andReturn().getResponse().getContentAsString()
                .replaceAll(".*\"id\":\"([^\"]+)\",\"slug\":\"" + delta.slug() + "\".*", "$1");
        mvc.perform(json(put("/api/admin/tenants/" + id + "/active").with(Users.admin()), "{\"active\": false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/owner/services").with(delta.owner())).andExpect(status().isForbidden());
        mvc.perform(get("/api/public/business").param("business", delta.slug())).andExpect(status().isNotFound());
    }
}
