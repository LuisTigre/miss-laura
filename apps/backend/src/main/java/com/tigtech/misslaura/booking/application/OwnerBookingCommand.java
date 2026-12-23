package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.catalog.domain.PaymentMode;

import java.time.Instant;
import java.util.UUID;

/**
 * The owner books for a client. Give {@code clientId} for an existing client, or a name (and optionally phone and
 * email) for a new or matching one. {@code groupId} defaults to the client's group, then to the group offering the service.
 * {@code serviceId} is optional (a time-only booking then needs {@code durationMinutes}, or uses the group's default length).
 * {@code priceCents} overrides the service price when set (otherwise the client's own price, the group's or the catalog's applies).
 * {@code agreedPriceCents} records a price agreed beforehand; it becomes the total. {@code paymentMode} says how she pays. The owner may book any time the calendar has free.
 */
public record OwnerBookingCommand(
        UUID groupId,
        UUID calendarId,
        UUID serviceId,
        Instant startAt,
        UUID clientId,
        String fullName,
        String phone,
        String email,
        String notes,
        String ownerNotes,
        Integer priceCents,
        Integer durationMinutes,
        Integer agreedPriceCents,
        PaymentMode paymentMode,
        UUID staffId
) {

    public OwnerBookingCommand(UUID groupId, UUID calendarId, UUID serviceId, Instant startAt, UUID clientId, String fullName, String phone,
                               String email, String notes, String ownerNotes, Integer priceCents, Integer durationMinutes,
                               Integer agreedPriceCents, PaymentMode paymentMode) {
        this(groupId, calendarId, serviceId, startAt, clientId, fullName, phone, email, notes, ownerNotes, priceCents, durationMinutes,
                agreedPriceCents, paymentMode, null);
    }

    public OwnerBookingCommand(UUID groupId, UUID calendarId, UUID serviceId, Instant startAt, UUID clientId, String fullName,
                               String phone, String email, String notes, String ownerNotes, Integer priceCents, Integer durationMinutes) {
        this(groupId, calendarId, serviceId, startAt, clientId, fullName, phone, email, notes, ownerNotes, priceCents, durationMinutes,
                null, null, null);
    }

    /** Books through the client's group (or the group offering the service) on that group's calendar, for the service's length. */
    public OwnerBookingCommand(UUID serviceId, Instant startAt, UUID clientId, String fullName, String phone, String email,
                               String notes, String ownerNotes, Integer priceCents) {
        this(null, null, serviceId, startAt, clientId, fullName, phone, email, notes, ownerNotes, priceCents, null);
    }
}
