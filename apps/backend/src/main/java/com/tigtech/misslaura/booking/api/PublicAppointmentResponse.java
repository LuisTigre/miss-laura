package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.AppointmentSummary;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;

import java.time.Instant;

public record PublicAppointmentResponse(
        String cancelToken,
        String serviceName,
        Instant startAt,
        Instant endAt,
        AppointmentStatus status,
        int priceCents,
        String currency,
        String fullName,
        boolean cancellable,
        String cancellationMessage,
        int depositCents,
        int paidCents,
        String paymentUrl,
        Instant paymentExpiresAt,
        boolean showPrices
) {

    static PublicAppointmentResponse from(AppointmentSummary summary) {
        AppointmentView a = summary.appointment();
        return new PublicAppointmentResponse(a.cancelToken(), a.serviceName(), a.startAt(), a.endAt(), a.status(),
                a.priceCents(), summary.currency(), a.clientName(), summary.cancellable(), summary.cancellationMessage(),
                a.depositCents(), a.paidCents(), summary.paymentUrl(), a.paymentExpiresAt(), summary.showPrices());
    }
}
