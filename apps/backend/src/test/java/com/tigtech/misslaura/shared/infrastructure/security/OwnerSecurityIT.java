package com.tigtech.misslaura.shared.infrastructure.security;

import com.tigtech.misslaura.support.Users;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OwnerSecurityIT {

    private static final String RANGE = "?from=2027-01-01T00:00:00Z&to=2027-02-01T00:00:00Z";

    @Autowired
    MockMvc mvc;

    private static List<MockHttpServletRequestBuilder> ownerEndpoints() {
        String id = UUID.randomUUID().toString();
        return List.of(
                get("/api/owner/services"),
                post("/api/owner/services"),
                put("/api/owner/services/" + id),
                delete("/api/owner/services/" + id),
                put("/api/owner/services/order"),
                get("/api/owner/availability?durationMinutes=60&from=2027-01-04&to=2027-01-05"),
                get("/api/owner/weekly-hours"),
                put("/api/owner/weekly-hours"),
                get("/api/owner/staff"),
                get("/api/owner/availability-exceptions?from=2027-01-04&to=2027-01-05"),
                post("/api/owner/availability-exceptions"),
                delete("/api/owner/availability-exceptions/" + id),
                get("/api/owner/time-blocks" + RANGE),
                post("/api/owner/time-blocks"),
                delete("/api/owner/time-blocks/" + id),
                get("/api/owner/appointments" + RANGE),
                get("/api/owner/appointments/" + id),
                post("/api/owner/appointments"),
                post("/api/owner/appointments/" + id + "/reschedule"),
                post("/api/owner/appointments/" + id + "/cancel"),
                post("/api/owner/appointments/" + id + "/status"),
                post("/api/owner/appointments/" + id + "/deposit-paid"),
                get("/api/owner/clients"),
                get("/api/owner/clients/" + id),
                get("/api/owner/settings"),
                put("/api/owner/settings"),
                get("/api/owner/notifications/settings"),
                put("/api/owner/notifications/settings"),
                get("/api/owner/notifications/log"),
                post("/api/owner/notifications/test-email"),
                post("/api/owner/notifications/test-sms"),
                post("/api/owner/notifications/calendar/check"),
                post("/api/owner/notifications/calendar/sync"),
                get("/api/owner/reviews"),
                put("/api/owner/reviews/" + id + "/visibility"),
                put("/api/owner/reviews/" + id + "/reply"),
                post("/api/owner/notifications/" + id + "/retry"));
    }

    @Test
    void aSignedInUserWhoIsNotTheOwnerGets403OnEveryOwnerEndpoint() throws Exception {
        for (MockHttpServletRequestBuilder endpoint : ownerEndpoints()) {
            mvc.perform(endpoint.with(Users.customer())).andExpect(status().isForbidden());
        }
    }

    @Test
    void anonymousCallersGet401OnEveryOwnerEndpoint() throws Exception {
        for (MockHttpServletRequestBuilder endpoint : ownerEndpoints()) {
            mvc.perform(endpoint).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void theOwnerGetsThrough() throws Exception {
        mvc.perform(get("/api/owner/services").with(Users.owner())).andExpect(status().isOk());
        mvc.perform(get("/api/owner/settings").with(Users.owner())).andExpect(status().isOk());
    }

    @Test
    void meTellsTheFrontendWhetherTheUserIsTheOwner() throws Exception {
        mvc.perform(get("/api/me").with(Users.owner())).andExpect(jsonPath("$.owner").value(true));
        mvc.perform(get("/api/me").with(Users.customer())).andExpect(jsonPath("$.owner").value(false));
    }

    @Test
    void publicEndpointsStayOpen() throws Exception {
        mvc.perform(get("/api/public/business")).andExpect(status().isOk());
        mvc.perform(get("/api/public/services")).andExpect(status().isOk());
    }
}
