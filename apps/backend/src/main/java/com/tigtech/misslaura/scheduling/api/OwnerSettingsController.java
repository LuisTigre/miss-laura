package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.domain.BusinessSettings;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/owner/settings")
@Tag(name = "Owner: settings")
public class OwnerSettingsController {

    private final BusinessSettingsService settings;

    public OwnerSettingsController(BusinessSettingsService settings) {
        this.settings = settings;
    }

    public record SettingsBody(
            @NotBlank @Size(max = 120) String businessName,
            @NotBlank @Size(max = 64) String timeZone,
            @Min(5) @Max(240) int slotIntervalMinutes,
            @Min(0) int minNoticeMinutes,
            @Min(1) @Max(730) int maxAdvanceDays,
            @Min(0) int bufferMinutes,
            @Min(0) int cancellationNoticeHours,
            String bookingIntro,
            @Size(max = 40) String contactPhone,
            @Size(max = 80) String instagramHandle
    ) {

        static SettingsBody from(BusinessSettings s) {
            return new SettingsBody(s.businessName(), s.timeZone(), s.slotIntervalMinutes(), s.minNoticeMinutes(),
                    s.maxAdvanceDays(), s.bufferMinutes(), s.cancellationNoticeHours(), s.bookingIntro(),
                    s.contactPhone(), s.instagramHandle());
        }

        BusinessSettings toDomain() {
            return new BusinessSettings(businessName, timeZone, slotIntervalMinutes, minNoticeMinutes, maxAdvanceDays,
                    bufferMinutes, cancellationNoticeHours, bookingIntro, contactPhone, instagramHandle);
        }
    }

    @GetMapping
    @Operation(summary = "Business details and booking rules")
    public SettingsBody get() {
        return SettingsBody.from(settings.get());
    }

    @PutMapping
    @Operation(summary = "Update business details and booking rules")
    public SettingsBody update(@Valid @RequestBody SettingsBody body) {
        return SettingsBody.from(settings.update(body.toDomain()));
    }
}
