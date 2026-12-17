package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record OwnerAppointmentResponse(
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
        UUID staffId,
        String staffName
) {

    static OwnerAppointmentResponse from(AppointmentView a, Map<UUID, String> staffNames) {
        return new OwnerAppointmentResponse(a.id(), a.serviceId(), a.serviceName(), a.clientId(), a.clientName(),
                a.clientPhone(), a.clientEmail(), a.startAt(), a.endAt(), a.status(), a.priceCents(), a.clientNotes(),
                a.ownerNotes(), a.cancelToken(), a.source(), a.cancelledAt(), a.createdAt(),
                a.depositCents(), a.paidCents(), a.paymentExpiresAt(), a.staffId(), staffNames.get(a.staffId()));
    }
}
