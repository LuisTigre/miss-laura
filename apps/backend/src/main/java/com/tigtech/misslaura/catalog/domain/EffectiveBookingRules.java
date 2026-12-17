package com.tigtech.misslaura.catalog.domain;

import java.util.UUID;

/**
 * The booking rules that apply once the chain business, group, link, client has been resolved. The most specific
 * level that sets a value wins; an explicit {@code false} or {@code 0} counts as set. This is the only place where
 * the fallback is implemented.
 */
public record EffectiveBookingRules(
        boolean showPrices,
        int minNoticeMinutes,
        int maxAdvanceDays,
        int cancellationNoticeHours,
        int bufferMinutes,
        ServiceSelection serviceSelection,
        UUID defaultServiceId,
        int timeOnlyDurationMinutes
) {

    /**
     * @param business the defaults; every field except {@code defaultServiceId} must be set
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
                first(chain, "timeOnlyDurationMinutes", RuleSet::timeOnlyDurationMinutes));
    }

    /** The rules for an owner who books at short notice: everything else still applies. */
    public EffectiveBookingRules withoutMinNotice() {
        return new EffectiveBookingRules(showPrices, 0, maxAdvanceDays, cancellationNoticeHours, bufferMinutes,
                serviceSelection, defaultServiceId, timeOnlyDurationMinutes);
    }

    private static RuleSet orEmpty(RuleSet level) {
        return level == null ? RuleSet.EMPTY : level;
    }

    private static <T> T first(RuleSet[] chain, String field, java.util.function.Function<RuleSet, T> getter) {
        T value = firstOrNull(chain, getter);
        if (value == null) {
            throw new IllegalArgumentException("The business defaults do not set " + field);
        }
        return value;
    }

    private static <T> T firstOrNull(RuleSet[] chain, java.util.function.Function<RuleSet, T> getter) {
        for (RuleSet level : chain) {
            T value = getter.apply(level);
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
