package com.tigtech.misslaura.booking.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** What attaching services to an appointment means for its total and for its length. Pure rules, no storage. */
public final class ServiceAttachmentRules {

    private ServiceAttachmentRules() {
    }

    /** A new length for an appointment that has not happened yet, to be applied only when the owner confirms. */
    public record LengthProposal(int durationMinutes, Instant endAt) {
    }

    /** The price before any agreed price: the attached services when there are some, else the price of what was booked. */
    public static int price(int bookedPriceCents, List<ServiceDone> done) {
        return done.isEmpty() ? bookedPriceCents : done.stream().mapToInt(ServiceDone::priceCents).sum();
    }

    /** The agreed price when there is one, else the sum of the attached services, else the booked price. */
    public static int total(Integer agreedPriceCents, int bookedPriceCents, List<ServiceDone> done) {
        return agreedPriceCents != null ? agreedPriceCents : price(bookedPriceCents, done);
    }

    /** The total after a loyalty discount; the discount can never push it below zero. */
    public static int afterDiscount(int totalCents, int discountCents) {
        return Math.max(0, totalCents - Math.max(0, discountCents));
    }

    /**
     * The length the appointment would have if it lasted as long as its attached services together. Only an appointment
     * that still holds a future time can change length; a completed, past, cancelled or no-show appointment never
     * touches the calendar. Empty when nothing is attached or the length would not change.
     */
    public static Optional<LengthProposal> proposeLength(AppointmentStatus status, Instant startAt, Instant endAt, Instant now,
                                                         List<ServiceDone> done) {
        if (done.isEmpty() || !AppointmentStatus.HOLDING_SLOT.contains(status) || !startAt.isAfter(now)) {
            return Optional.empty();
        }
        int minutes = done.stream().mapToInt(ServiceDone::durationMinutes).sum();
        if (minutes < 1 || Duration.between(startAt, endAt).toMinutes() == minutes) {
            return Optional.empty();
        }
        return Optional.of(new LengthProposal(minutes, startAt.plus(Duration.ofMinutes(minutes))));
    }
}
