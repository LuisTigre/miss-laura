package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.AppointmentSummary;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;

import com.tigtech.misslaura.catalog.domain.PaymentMode;

import java.time.Instant;
import java.util.List;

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
        boolean showPrices,
        Integer agreedPriceCents,
        PaymentMode paymentMode,
        String manualPaymentInstructions,
        List<String> answers,
        int cancellationNoticeHours,
        String linkName,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Who does it; null without staff members") String staffName
) {

    static PublicAppointmentResponse from(AppointmentSummary summary) {
        AppointmentView a = summary.appointment();
        boolean prices = summary.showPrices();
        return new PublicAppointmentResponse(a.cancelToken(), a.serviceName(), a.startAt(), a.endAt(), a.status(),
                prices ? a.priceCents() : 0, summary.currency(), a.clientName(), summary.cancellable(), summary.cancellationMessage(),
                prices ? a.depositCents() : 0, prices ? a.paidCents() : 0, summary.paymentUrl(), a.paymentExpiresAt(), summary.showPrices(),
                a.agreedPriceCents(), a.paymentMode(), summary.manualPaymentInstructions(), summary.answerLines(),
                summary.cancellationNoticeHours(), summary.linkName(), a.staffName());
    }
}
