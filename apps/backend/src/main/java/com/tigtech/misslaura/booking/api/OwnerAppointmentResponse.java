package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;

import com.tigtech.misslaura.catalog.domain.PaymentMode;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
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
        UUID groupId,
        UUID calendarId,
        UUID bookingLinkId,
        Integer agreedPriceCents,
        int totalCents,
        PaymentMode paymentMode,
        List<Answer> answers,
        List<ServiceDoneBody> servicesDone,
        @Schema(description = "The loyalty reward used on this appointment; the total already has its discount taken off") LoyaltyBody loyalty,
        @Schema(description = "The staff member who does it; null without staff members") UUID staffId,
        @Schema(description = "Their name when booked, kept after they are removed") String staffName
) {

    /** One survey answer as it was given, with the question's label as it was at booking time. */
    public record Answer(UUID questionId, String label, String type, Object answer) {
    }

    public record LoyaltyBody(UUID rewardId, String rewardName, int pointsSpent, int discountCents) {
    }

    /** A service recorded as done: its name and duration as they were when attached, and the price (editable). */
    public record ServiceDoneBody(UUID id, UUID serviceId, String name, int priceCents, int durationMinutes, Instant createdAt) {
    }

    static OwnerAppointmentResponse from(AppointmentView a) {
        return new OwnerAppointmentResponse(a.id(), a.serviceId(), a.serviceName(), a.clientId(), a.clientName(),
                a.clientPhone(), a.clientEmail(), a.startAt(), a.endAt(), a.status(), a.priceCents(), a.clientNotes(),
                a.ownerNotes(), a.cancelToken(), a.source(), a.cancelledAt(), a.createdAt(),
                a.depositCents(), a.paidCents(), a.paymentExpiresAt(), a.groupId(), a.calendarId(), a.bookingLinkId(),
                a.agreedPriceCents(), a.totalCents(), a.paymentMode(), answers(a),
                a.servicesDone().stream().map(d -> new ServiceDoneBody(d.id(), d.serviceId(), d.serviceName(), d.priceCents(),
                        d.durationMinutes(), d.createdAt())).toList(),
                a.loyalty() == null ? null : new LoyaltyBody(a.loyalty().rewardId(), a.loyalty().rewardName(), a.loyalty().pointsSpent(),
                        a.loyalty().discountCents()), a.staffId(), a.staffName());
    }

    private static List<Answer> answers(AppointmentView a) {
        return a.answers().entrySet().stream()
                .sorted(Comparator.comparingInt(e -> e.getValue().order()))
                .map(e -> new Answer(UUID.fromString(e.getKey()), e.getValue().label(), e.getValue().type().name(), e.getValue().answer()))
                .toList();
    }
}
