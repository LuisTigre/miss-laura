package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentView;

import java.util.List;

/**
 * What the client sees after booking and on the cancel page.
 *
 * @param manualPaymentInstructions how to pay, only for a booking paid by cash or transfer that is not settled
 * @param answerLines               the survey answers as "Label: answer" lines
 * @param cancellationNoticeHours   the cancellation rule in force for this booking (the group's, the link's, the client's)
 * @param linkName                  the title of the booking link it was made through, or null
 */
public record AppointmentSummary(
        AppointmentView appointment,
        String currency,
        boolean cancellable,
        String cancellationMessage,
        String paymentUrl,
        boolean showPrices,
        String manualPaymentInstructions,
        List<String> answerLines,
        int cancellationNoticeHours,
        String linkName
) {

    public AppointmentSummary(AppointmentView appointment, String currency, boolean cancellable, String cancellationMessage,
                              String paymentUrl, boolean showPrices) {
        this(appointment, currency, cancellable, cancellationMessage, paymentUrl, showPrices, null, List.of(), 24, null);
    }
}
