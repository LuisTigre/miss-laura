package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.application.BusinessProfileService;
import com.tigtech.misslaura.scheduling.domain.BusinessProfile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/owner/settings/profile")
@Tag(name = "Owner: settings")
public class OwnerProfileController {

    private final BusinessProfileService profiles;

    public OwnerProfileController(BusinessProfileService profiles) {
        this.profiles = profiles;
    }

    public record ProfileBody(
            @Schema(description = "An address from POST /api/owner/images, or null for none") @Size(max = 500) String logoUrl,
            @Schema(description = "An address from POST /api/owner/images, or null for none") @Size(max = 500) String coverUrl,
            @Schema(description = "#rrggbb, or null for the app's own colour") @Size(max = 7) String brandColor,
            @Size(max = 40) String whatsapp,
            @Size(max = 300) String address,
            @Schema(description = "ISO code of the currency of new services, e.g. PLN") @Size(max = 3) String defaultCurrency
    ) {

        static ProfileBody from(BusinessProfile p) {
            return new ProfileBody(p.logoUrl(), p.coverUrl(), p.brandColor(), p.whatsapp(), p.address(), p.defaultCurrency());
        }

        BusinessProfile toDomain() {
            return new BusinessProfile(logoUrl, coverUrl, brandColor, whatsapp, address, defaultCurrency);
        }
    }

    @GetMapping
    @Operation(summary = "The business's brand, contact details and default currency")
    public ProfileBody get() {
        return ProfileBody.from(profiles.get());
    }

    @PutMapping
    @Operation(summary = "Update the business's brand, contact details and default currency")
    public ProfileBody update(@Valid @RequestBody ProfileBody body) {
        return ProfileBody.from(profiles.update(body.toDomain()));
    }
}
