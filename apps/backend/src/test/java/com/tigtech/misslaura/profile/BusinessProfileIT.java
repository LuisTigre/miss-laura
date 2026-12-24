package com.tigtech.misslaura.profile;

import com.tigtech.misslaura.booking.application.PaymentTestConfig;
import com.tigtech.misslaura.identity.infrastructure.DefaultTenantInitializer;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.support.TestClockConfig;
import com.tigtech.misslaura.support.Users;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The business profile: brand, contact, currency, the public page showing it, and the upload without a storage key. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class, PaymentTestConfig.class})
class BusinessProfileIT {

    private static final String STORE = "http://127.0.0.1:54321/storage/v1/object/public/business-images/";
    private static final String EMPTY = """
            {"logoUrl": null, "coverUrl": null, "brandColor": null, "whatsapp": null, "address": null, "defaultCurrency": "PLN"}""";

    @Autowired
    MockMvc mvc;

    @AfterEach
    void clear() throws Exception {
        mvc.perform(put("/api/owner/settings/profile").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(EMPTY))
                .andExpect(status().isOk());
    }

    private String logo() {
        return STORE + DefaultTenantInitializer.DEFAULT_ID + "/logo-" + UUID.randomUUID() + ".webp";
    }

    @Test
    void savesTheProfileAndShowsItOnTheBookingPage() throws Exception {
        String logo = logo();
        mvc.perform(put("/api/owner/settings/profile").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"logoUrl": "%s", "coverUrl": null, "brandColor": "#A8558C", "whatsapp": " +48 600 100 200 ",
                         "address": "ul. Półwiejska 2, Poznań", "defaultCurrency": "eur"}""".formatted(logo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brandColor").value("#a8558c"))
                .andExpect(jsonPath("$.whatsapp").value("+48 600 100 200"))
                .andExpect(jsonPath("$.defaultCurrency").value("EUR"));

        mvc.perform(get("/api/public/business"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logoUrl").value(logo))
                .andExpect(jsonPath("$.brandColor").value("#a8558c"))
                .andExpect(jsonPath("$.address").value("ul. Półwiejska 2, Poznań"))
                .andExpect(jsonPath("$.coverUrl").value(nullValue()));

        // The logo is copied onto the business for the owner's header.
        mvc.perform(get("/api/me").with(Users.owner())).andExpect(jsonPath("$.business.logoUrl").value(logo));
    }

    @Test
    void refusesBadValues() throws Exception {
        String[] bodies = {
                EMPTY.replace("\"brandColor\": null", "\"brandColor\": \"pink\""),
                EMPTY.replace("\"whatsapp\": null", "\"whatsapp\": \"call me\""),
                EMPTY.replace("\"PLN\"", "\"XYZ\""),
                // Only images uploaded here, for this business, may be used.
                EMPTY.replace("\"logoUrl\": null", "\"logoUrl\": \"https://example.com/logo.png\""),
                EMPTY.replace("\"coverUrl\": null", "\"coverUrl\": \"" + STORE + UUID.randomUUID() + "/cover-" + UUID.randomUUID() + ".webp\""),
        };
        for (String body : bodies) {
            mvc.perform(put("/api/owner/settings/profile").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void uploadSaysItIsNotSetUpWithoutAStorageKey() throws Exception {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a};
        mvc.perform(multipart("/api/owner/images").file(new MockMultipartFile("file", "logo.png", "image/png", png))
                        .param("kind", "logo").with(Users.owner()))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(multipart("/api/owner/images").file(new MockMultipartFile("file", "logo.png", "image/png", png))
                        .param("kind", "logo").with(Users.customer()))
                .andExpect(status().isForbidden());
    }
}
