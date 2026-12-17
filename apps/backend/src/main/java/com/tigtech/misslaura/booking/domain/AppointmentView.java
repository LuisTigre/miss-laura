package com.tigtech.misslaura.booking.domain;

import com.tigtech.misslaura.catalog.domain.PaymentMode;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** An appointment together with the client details the owner's calendar shows. */
public record AppointmentView(
        UUID id,
        UUID serviceId,
        String serviceName,
        UUID clientId,
        String clientName,
        String clientPhone,
        String clientEmail,
        Instant startAt,
        Instant endAt,
        AppointmentStatus status,
        int priceCents,
        String clientNotes,
        String ownerNotes,
        String cancelToken,
        AppointmentSource source,
        Instant cancelledAt,
        Instant createdAt,
        int depositCents,
        int paidCents,
        Instant paymentExpiresAt,
        UUID calendarId,
        UUID groupId,
        UUID bookingLinkId,
        Integer agreedPriceCents,
        Map<String, StoredAnswer> answers,
        PaymentMode paymentMode
) {

    /** The agreed price when there is one, else the price of what was booked. */
    public int totalCents() {
        return agreedPriceCents != null ? agreedPriceCents : priceCents;
    }
}
