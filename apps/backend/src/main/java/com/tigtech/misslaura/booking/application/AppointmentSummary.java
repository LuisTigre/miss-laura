package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentView;

/** What the client sees after booking and on the cancel page. */
public record AppointmentSummary(
        AppointmentView appointment,
        String currency,
        boolean cancellable,
        String cancellationMessage,
        String paymentUrl,
        boolean showPrices
) {
}
