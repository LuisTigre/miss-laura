package com.tigtech.misslaura.catalog.domain;

import java.util.Set;
import java.util.UUID;

/**
 * Booking rules at one level of the chain business, group, link, client. A {@code null} field means
 * "inherit from the level above". The business level is the only one that must be complete.
 *
 * <p>The survey is the one rule with three states: {@code surveyId} picks a survey, {@code noSurvey = true} says "no
 * survey here" explicitly, and both empty inherits. {@code depositCents} is a client-level override only (a loyal
 * client with no deposit); the group and link levels never set it. The manual payment instructions and the two email
 * texts are plain text with simple placeholders.
 */
public record RuleSet(
        Boolean showPrices,
        Integer minNoticeMinutes,
        Integer maxAdvanceDays,
        Integer cancellationNoticeHours,
        Integer bufferMinutes,
        ServiceSelection serviceSelection,
        UUID defaultServiceId,
        Integer timeOnlyDurationMinutes,
        Boolean askAgreedPrice,
        UUID surveyId,
        Boolean noSurvey,
        Set<PaymentMode> paymentModes,
        String manualPaymentInstructions,
        String confirmationMessage,
        String welcomeMessage,
        Integer depositCents
) {

    /** A level that overrides nothing. */
    public static final RuleSet EMPTY = new RuleSet(null, null, null, null, null, null, null, null);

    /** The rules that existed before booking content: everything about content inherits. */
    public RuleSet(Boolean showPrices, Integer minNoticeMinutes, Integer maxAdvanceDays, Integer cancellationNoticeHours,
                   Integer bufferMinutes, ServiceSelection serviceSelection, UUID defaultServiceId, Integer timeOnlyDurationMinutes) {
        this(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, bufferMinutes, serviceSelection,
                defaultServiceId, timeOnlyDurationMinutes, null, null, null, null, null, null, null, null);
    }

    public RuleSet {
        paymentModes = paymentModes == null ? null : Set.copyOf(paymentModes);
    }
}
