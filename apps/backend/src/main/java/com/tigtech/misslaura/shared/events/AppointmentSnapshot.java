package com.tigtech.misslaura.shared.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Everything other modules need to know about an appointment when something happens to it. Events carry a copy,
 * so listeners never have to reach back into the booking module.
 */
public record AppointmentSnapshot(
        UUID appointmentId,
        String serviceName,
        Instant startAt,
        Instant endAt,
        int priceCents,
        int depositCents,
        int paidCents,
        String currency,
        String clientName,
        String clientPhone,
        String clientEmail,
        String clientNotes,
        String cancelToken,
        boolean bookedByOwner,
        BookingContent content
) {

    public AppointmentSnapshot {
        content = content == null ? BookingContent.NONE : content;
    }

    public AppointmentSnapshot(UUID appointmentId, String serviceName, Instant startAt, Instant endAt, int priceCents, int depositCents,
                               int paidCents, String currency, String clientName, String clientPhone, String clientEmail,
                               String clientNotes, String cancelToken, boolean bookedByOwner) {
        this(appointmentId, serviceName, startAt, endAt, priceCents, depositCents, paidCents, currency, clientName, clientPhone,
                clientEmail, clientNotes, cancelToken, bookedByOwner, BookingContent.NONE);
    }

    /** The agreed price when there is one, else the price of what was booked. */
    public int totalCents() {
        return content.agreedPriceCents() != null ? content.agreedPriceCents() : priceCents;
    }

    /** What to call the appointment in a message: the service, else the booking link, never the word "null". */
    public String displayName() {
        if (serviceName != null && !serviceName.isBlank() && !"null".equalsIgnoreCase(serviceName.trim())) {
            return serviceName.trim();
        }
        String link = content.linkName();
        return link != null && !link.isBlank() ? link.trim() : "Appointment";
    }
}
