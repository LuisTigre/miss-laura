package com.tigtech.misslaura.catalog.domain;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * The booking rules that apply once the chain business, group, link, client has been resolved. The most specific
 * level that sets a value wins; an explicit {@code false} or {@code 0} counts as set. This is the only place where
 * the fallback is implemented.
 *
 * <p>{@code surveyId} is null when no survey applies. {@code clientDepositCents} is the client's own deposit, null
 * when she has none. {@code manualPaymentInstructions}, {@code confirmationMessage} and {@code welcomeMessage} are
 * null when no level sets them.
 */
public record EffectiveBookingRules(
        boolean showPrices,
        int minNoticeMinutes,
        int maxAdvanceDays,
        int cancellationNoticeHours,
        int bufferMinutes,
        ServiceSelection serviceSelection,
        UUID defaultServiceId,
        int timeOnlyDurationMinutes,
        boolean askAgreedPrice,
        UUID surveyId,
        Set<PaymentMode> paymentModes,
        String manualPaymentInstructions,
        String confirmationMessage,
        String welcomeMessage,
        Integer clientDepositCents
) {

    /** Rules with the booking-content fields at their plainest: no agreed price, no survey, online payment only. */
    public EffectiveBookingRules(boolean showPrices, int minNoticeMinutes, int maxAdvanceDays, int cancellationNoticeHours,
                                 int bufferMinutes, ServiceSelection serviceSelection, UUID defaultServiceId, int timeOnlyDurationMinutes) {
        this(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, bufferMinutes, serviceSelection,
                defaultServiceId, timeOnlyDurationMinutes, false, null, EnumSet.of(PaymentMode.ONLINE), null, null, null, null);
    }

    /**
     * @param business the defaults; every field except {@code defaultServiceId} and the texts must be set
     * @param group    the client group, or {@code null}
     * @param link     the booking link, or {@code null}
     * @param client   one client, or {@code null} for an anonymous visitor
     */
    public static EffectiveBookingRules resolve(RuleSet business, RuleSet group, RuleSet link, RuleSet client) {
        RuleSet[] chain = {orEmpty(client), orEmpty(link), orEmpty(group), business};
        return new EffectiveBookingRules(
                first(chain, "showPrices", RuleSet::showPrices),
                first(chain, "minNoticeMinutes", RuleSet::minNoticeMinutes),
                first(chain, "maxAdvanceDays", RuleSet::maxAdvanceDays),
                first(chain, "cancellationNoticeHours", RuleSet::cancellationNoticeHours),
                first(chain, "bufferMinutes", RuleSet::bufferMinutes),
                first(chain, "serviceSelection", RuleSet::serviceSelection),
                firstOrNull(chain, RuleSet::defaultServiceId),
                first(chain, "timeOnlyDurationMinutes", RuleSet::timeOnlyDurationMinutes),
                first(chain, "askAgreedPrice", RuleSet::askAgreedPrice),
                surveyOf(chain),
                first(chain, "paymentModes", RuleSet::paymentModes),
                firstOrNull(chain, RuleSet::manualPaymentInstructions),
                firstOrNull(chain, RuleSet::confirmationMessage),
                firstOrNull(chain, RuleSet::welcomeMessage),
                firstOrNull(chain, RuleSet::depositCents));
    }

    /** The rules for an owner who books at short notice: everything else still applies. */
    public EffectiveBookingRules withoutMinNotice() {
        return new EffectiveBookingRules(showPrices, 0, maxAdvanceDays, cancellationNoticeHours, bufferMinutes,
                serviceSelection, defaultServiceId, timeOnlyDurationMinutes, askAgreedPrice, surveyId, paymentModes,
                manualPaymentInstructions, confirmationMessage, welcomeMessage, clientDepositCents);
    }

    /** The rules a matched client brings to a group link: price, deposit, payment and cancellation only. Availability stays the link's. */
    public EffectiveBookingRules withClientTerms(EffectiveBookingRules withClient) {
        return new EffectiveBookingRules(withClient.showPrices, minNoticeMinutes, maxAdvanceDays, withClient.cancellationNoticeHours,
                bufferMinutes, serviceSelection, defaultServiceId, timeOnlyDurationMinutes, askAgreedPrice, surveyId,
                withClient.paymentModes, manualPaymentInstructions, confirmationMessage, welcomeMessage, withClient.clientDepositCents);
    }

    private static UUID surveyOf(RuleSet[] chain) {
        for (RuleSet level : chain) {
            if (Boolean.TRUE.equals(level.noSurvey())) {
                return null;
            }
            if (level.surveyId() != null) {
                return level.surveyId();
            }
        }
        return null;
    }

    private static RuleSet orEmpty(RuleSet level) {
        return level == null ? RuleSet.EMPTY : level;
    }

    private static <T> T first(RuleSet[] chain, String field, Function<RuleSet, T> getter) {
        T value = firstOrNull(chain, getter);
        if (value == null) {
            throw new IllegalArgumentException("The business defaults do not set " + field);
        }
        return value;
    }

    private static <T> T firstOrNull(RuleSet[] chain, Function<RuleSet, T> getter) {
        for (RuleSet level : chain) {
            T value = getter.apply(level);
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
