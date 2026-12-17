package com.tigtech.misslaura.scheduling.domain;

import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;

import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

/** The business details and the default booking rules that groups, links and clients can override. There is exactly one set. */
public record BusinessSettings(
        String businessName,
        String timeZone,
        int slotIntervalMinutes,
        int minNoticeMinutes,
        int maxAdvanceDays,
        int bufferMinutes,
        int cancellationNoticeHours,
        String bookingIntro,
        String contactPhone,
        String instagramHandle,
        boolean showPrices,
        ServiceSelection serviceSelection,
        UUID defaultServiceId,
        int timeOnlyDurationMinutes,
        boolean askAgreedPrice,
        UUID surveyId,
        Set<PaymentMode> paymentModes,
        String manualPaymentInstructions,
        String confirmationMessage,
        String welcomeMessage
) {

    /** Settings with the booking content at its plainest: no agreed price, no survey, online payment, default email texts. */
    public BusinessSettings(String businessName, String timeZone, int slotIntervalMinutes, int minNoticeMinutes, int maxAdvanceDays,
                            int bufferMinutes, int cancellationNoticeHours, String bookingIntro, String contactPhone,
                            String instagramHandle, boolean showPrices, ServiceSelection serviceSelection, UUID defaultServiceId,
                            int timeOnlyDurationMinutes) {
        this(businessName, timeZone, slotIntervalMinutes, minNoticeMinutes, maxAdvanceDays, bufferMinutes, cancellationNoticeHours,
                bookingIntro, contactPhone, instagramHandle, showPrices, serviceSelection, defaultServiceId, timeOnlyDurationMinutes,
                false, null, Set.of(PaymentMode.ONLINE), null, null, null);
    }

    public ZoneId zone() {
        return ZoneId.of(timeZone);
    }

    public RuleSet ruleSet() {
        return new RuleSet(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, bufferMinutes,
                serviceSelection, defaultServiceId, timeOnlyDurationMinutes, askAgreedPrice, surveyId, null, paymentModes,
                manualPaymentInstructions, confirmationMessage, welcomeMessage, null);
    }
}
