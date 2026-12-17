package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.util.Set;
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
        @Min(1) @Max(1440) Integer timeOnlyDurationMinutes,
        @Schema(description = "true adds a required \"Agreed price\" field to the booking form") Boolean askAgreedPrice,
        @Schema(description = "The survey the client answers; null inherits (unless noSurvey is true)") UUID surveyId,
        @Schema(description = "true: no survey on this level, whatever the level above says") Boolean noSurvey,
        @Schema(description = "ONLINE, MANUAL or both (the client then chooses); null inherits") Set<PaymentMode> paymentModes,
        @Size(max = 4000) String manualPaymentInstructions,
        @Size(max = 4000) String confirmationMessage,
        @Size(max = 4000) String welcomeMessage
) {

    public static RuleBody of(RuleSet r) {
        return new RuleBody(r.showPrices(), r.minNoticeMinutes(), r.maxAdvanceDays(), r.cancellationNoticeHours(),
                r.bufferMinutes(), r.serviceSelection(), r.defaultServiceId(), r.timeOnlyDurationMinutes(),
                r.askAgreedPrice(), r.surveyId(), r.noSurvey(), r.paymentModes(), r.manualPaymentInstructions(),
                r.confirmationMessage(), r.welcomeMessage());
    }

    public static RuleBody of(EffectiveBookingRules r) {
        return new RuleBody(r.showPrices(), r.minNoticeMinutes(), r.maxAdvanceDays(), r.cancellationNoticeHours(),
                r.bufferMinutes(), r.serviceSelection(), r.defaultServiceId(), r.timeOnlyDurationMinutes(),
                r.askAgreedPrice(), r.surveyId(), r.surveyId() == null ? Boolean.TRUE : null, r.paymentModes(),
                r.manualPaymentInstructions(), r.confirmationMessage(), r.welcomeMessage());
    }

    /** Blank texts count as "not set": the level inherits. */
    public RuleSet toRuleSet() {
        return new RuleSet(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, bufferMinutes,
                serviceSelection, defaultServiceId, timeOnlyDurationMinutes, askAgreedPrice, surveyId, noSurvey,
                paymentModes == null || paymentModes.isEmpty() ? null : paymentModes,
                blankToNull(manualPaymentInstructions), blankToNull(confirmationMessage), blankToNull(welcomeMessage), null);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
