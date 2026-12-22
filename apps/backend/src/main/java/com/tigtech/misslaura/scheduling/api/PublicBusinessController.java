package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.scheduling.application.BusinessProfileService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/business")
@Tag(name = "Public booking")
@SecurityRequirements
public class PublicBusinessController {

    private final BusinessSettingsService settings;
    private final BusinessProfileService profiles;
    private final TenantDirectory tenants;

    public PublicBusinessController(BusinessSettingsService settings, BusinessProfileService profiles, TenantDirectory tenants) {
        this.settings = settings;
        this.profiles = profiles;
        this.tenants = tenants;
    }

    @GetMapping
    @Operation(summary = "Business name, intro, brand, contact details and time zone for the booking page")
    public PublicBusinessResponse business() {
        return PublicBusinessResponse.from(settings.get(), profiles.get(), tenants.current().orElse(null));
    }
}
