package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.support.Users;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OwnerCatalogIT {

    @Autowired
    MockMvc mvc;

    private String createService(String name, String slug) throws Exception {
        String body = """
                {"name": "%s", "slug": %s, "description": "d", "durationMinutes": 180, "priceCents": 25000,
                 "currency": "PLN", "color": "#7c3aed", "active": true}""".formatted(name, slug == null ? "null" : "\"" + slug + "\"");
        String response = mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void theOwnerCreatesEditsAndDeactivatesServices() throws Exception {
        String id = createService("Knotless braids", null);

        mvc.perform(get("/api/owner/services").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].slug").value("knotless-braids"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[0].schedulingMode").value("FIXED_SLOTS"))
                .andExpect(jsonPath("$[0].usedBy", hasSize(0)));

        mvc.perform(put("/api/owner/services/" + id).with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Knotless braids XL", "slug": "knotless", "description": "new", "durationMinutes": 240,
                                 "priceCents": 30000, "currency": "PLN", "color": "#112233", "active": true,
                                 "schedulingMode": "FLEXIBLE"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schedulingMode").value("FLEXIBLE"))
                .andExpect(jsonPath("$.slug").value("knotless"))
                .andExpect(jsonPath("$.durationMinutes").value(240));

        mvc.perform(delete("/api/owner/services/" + id).with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/owner/services").with(Users.owner())).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void duplicateSlugAndInvalidInputAreRejected() throws Exception {
        createService("One", "same");

        mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Two\", \"slug\": \"same\", \"durationMinutes\": 60, \"priceCents\": 0, \"active\": true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\", \"durationMinutes\": 60, \"priceCents\": 0, \"active\": true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"X\", \"durationMinutes\": 0, \"priceCents\": 0, \"active\": true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/services/00000000-0000-0000-0000-000000000000").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"X\", \"durationMinutes\": 60, \"priceCents\": 0, \"active\": true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void aServiceCanAskForADepositUpToItsPrice() throws Exception {
        String body = """
                {"name": "Braids", "slug": "braids", "description": "d", "durationMinutes": 120, "priceCents": 30000,
                 "depositCents": %d, "currency": "PLN", "color": "#7c3aed", "active": true}""";

        mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body.formatted(10000)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.depositCents").value(10000));
        mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(30001).replace("braids", "braids-2")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(-1).replace("braids", "braids-3")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void servicesCanBeReordered() throws Exception {
        String a = createService("Aaa", "aaa");
        String b = createService("Bbb", "bbb");

        mvc.perform(put("/api/owner/services/order").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\": [\"" + b + "\", \"" + a + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("bbb"));
        mvc.perform(get("/api/owner/services").with(Users.owner()))
                .andExpect(jsonPath("$[0].slug").value("bbb"))
                .andExpect(jsonPath("$[1].slug").value("aaa"));
        mvc.perform(put("/api/owner/services/order").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\": [\"" + b + "\"]}"))
                .andExpect(status().isBadRequest());
    }
}
