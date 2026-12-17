package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PublicCatalogIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;

    @BeforeEach
    void services() {
        var box = catalog.create(new ServiceCommand("Box braids", "box-braids", "Long box braids", 240, 45000, "PLN", "#c2410c", true));
        var knotless = catalog.create(new ServiceCommand("Knotless braids", null, null, 300, 60000, "PLN", "#7c3aed", true));
        var retired = catalog.create(new ServiceCommand("Retired", "retired", null, 60, 10000, "PLN", "#000000", true));
        catalog.deactivate(retired.id());
        catalog.reorder(List.of(knotless.id(), box.id(), retired.id()));
    }

    @Test
    void listsOnlyActiveServicesInTheOwnersOrderWithoutAnyToken() throws Exception {
        mvc.perform(get("/api/public/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].slug").value("knotless-braids"))
                .andExpect(jsonPath("$[0].durationMinutes").value(300))
                .andExpect(jsonPath("$[0].priceCents").value(60000))
                .andExpect(jsonPath("$[0].currency").value("PLN"))
                .andExpect(jsonPath("$[1].slug").value("box-braids"));
    }

    @Test
    void returnsOneServiceBySlug() throws Exception {
        mvc.perform(get("/api/public/services/box-braids"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Box braids"))
                .andExpect(jsonPath("$.description").value("Long box braids"));
    }

    @Test
    void anInactiveOrUnknownServiceIsNotFound() throws Exception {
        mvc.perform(get("/api/public/services/retired"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").exists());
        mvc.perform(get("/api/public/services/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
