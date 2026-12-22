package com.tigtech.misslaura.profile;

import com.jayway.jsonpath.JsonPath;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.GroupCommand;
import com.tigtech.misslaura.catalog.application.GroupServiceCommand;
import com.tigtech.misslaura.catalog.application.LinkCommand;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.DisplayStyle;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import com.tigtech.misslaura.identity.infrastructure.DefaultTenantInitializer;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import com.tigtech.misslaura.support.BookingFixture;
import com.tigtech.misslaura.support.TestClockConfig;
import com.tigtech.misslaura.support.Users;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Services with photos, and a group that shows its services as a catalog on the booking page. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, BookingFixture.class})
class ServiceCatalogIT {

    private static final String STORE = "http://127.0.0.1:54321/storage/v1/object/public/business-images/";

    @Autowired
    MockMvc mvc;
    @Autowired
    BookingFixture fixture;
    @Autowired
    ClientGroupService groups;
    @Autowired
    CatalogService catalog;
    @Autowired
    BookingLinkService links;

    private static String photo() {
        return STORE + DefaultTenantInitializer.DEFAULT_ID + "/service-" + UUID.randomUUID() + ".webp";
    }

    private static String body(String slug, String photos) {
        String list = photos == null ? "" : ", \"photoUrls\": " + photos;
        return """
                {"name": "Box braids %s", "slug": "%s", "description": "Long box braids", "durationMinutes": 240,
                 "priceCents": 40000, "depositCents": 0, "currency": "PLN", "color": "#c2410c", "active": true%s}"""
                .formatted(slug, slug, list);
    }

    /** A group of its own that shows the service as a catalog, with a link where clients choose: other tests are not touched. */
    private record CatalogPage(UUID groupId, String linkSlug) {
    }

    private CatalogPage catalogGroupWith(UUID serviceId) {
        return TenantContext.call(DefaultTenantInitializer.DEFAULT_ID, () -> {
            fixture.group(); // the Default group exists first, so this one is an ordinary group
            String slug = "shop-" + UUID.randomUUID().toString().substring(0, 8);
            ClientGroupView g = groups.create(new GroupCommand("Shop " + slug, slug, "#c2410c", null, 0, true,
                    fixture.calendar().id(), RuleSet.EMPTY, DisplayStyle.CATALOG));
            groups.replaceServices(g.id(), List.of(new GroupServiceCommand(serviceId, null, null)));
            var link = links.create(new LinkCommand(g.id(), "Shop", slug, null, false, true,
                    new RuleSet(null, null, null, null, null, ServiceSelection.CLIENT_CHOOSES, null, null), Set.of(), null));
            return new CatalogPage(g.id(), link.slug());
        });
    }

    @Test
    void aServiceKeepsItsGalleryAndTheCatalogShowsIt() throws Exception {
        String slug = "braids-" + UUID.randomUUID().toString().substring(0, 8);
        String first = photo();
        String second = photo();
        String created = mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(slug, "[\"%s\", \"%s\"]".formatted(first, second))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.photoUrls", contains(first, second)))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.id");

        // Saving without photos keeps them; an empty list removes them.
        mvc.perform(put("/api/owner/services/" + id).with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body(slug, null)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoUrls", hasSize(2)));

        CatalogPage page = catalogGroupWith(UUID.fromString(id));
        try {
            mvc.perform(get("/api/public/links/" + page.linkSlug()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.displayStyle").value("CATALOG"))
                    .andExpect(jsonPath("$.services[0].photoUrls", contains(first, second)));
        } finally {
            TenantContext.run(DefaultTenantInitializer.DEFAULT_ID, () -> groups.delete(page.groupId()));
        }

        mvc.perform(put("/api/owner/services/" + id).with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body(slug, "[]")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoUrls", hasSize(0)));
    }

    @Test
    void onlyItsOwnUploadsAndAtMostSixPhotos() throws Exception {
        String slug = "braids-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(slug, "[\"https://example.com/a.jpg\"]")))
                .andExpect(status().isBadRequest());
        String seven = "[" + String.join(",", java.util.stream.Stream.generate(() -> "\"" + photo() + "\"").limit(7).toList()) + "]";
        mvc.perform(post("/api/owner/services").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body(slug, seven)))
                .andExpect(status().isBadRequest());
    }
}
