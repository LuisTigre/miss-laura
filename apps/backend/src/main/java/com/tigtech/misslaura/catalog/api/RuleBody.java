package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.UUID;

/** The booking rules of one level. In a request, a {@code null} field means "inherit from the level above". */
public record RuleBody(
        @Schema(description = "false hides every price on the public pages") Boolean showPrices,
        @Min(0) Integer minNoticeMinutes,
        @Min(1) @Max(730) Integer maxAdvanceDays,
        @Min(0) Integer cancellationNoticeHours,
        @Min(0) Integer bufferMinutes,
        ServiceSelection serviceSelection,
        UUID defaultServiceId,
        @Min(1) @Max(1440) Integer timeOnlyDurationMinutes
) {

    public static RuleBody of(RuleSet r) {
        return new RuleBody(r.showPrices(), r.minNoticeMinutes(), r.maxAdvanceDays(), r.cancellationNoticeHours(),
                r.bufferMinutes(), r.serviceSelection(), r.defaultServiceId(), r.timeOnlyDurationMinutes());
    }

    public static RuleBody of(EffectiveBookingRules r) {
        return new RuleBody(r.showPrices(), r.minNoticeMinutes(), r.maxAdvanceDays(), r.cancellationNoticeHours(),
                r.bufferMinutes(), r.serviceSelection(), r.defaultServiceId(), r.timeOnlyDurationMinutes());
    }

    public RuleSet toRuleSet() {
        return new RuleSet(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, bufferMinutes,
                serviceSelection, defaultServiceId, timeOnlyDurationMinutes);
    }
}
