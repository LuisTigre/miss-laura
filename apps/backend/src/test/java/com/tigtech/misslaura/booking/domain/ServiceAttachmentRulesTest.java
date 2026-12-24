package com.tigtech.misslaura.booking.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceAttachmentRulesTest {

    private static final Instant NOW = Instant.parse("2027-01-04T07:00:00Z");
    private static final Instant START = Instant.parse("2027-01-05T09:00:00Z");
    private static final Instant END = START.plusSeconds(6 * 3600);

    private static ServiceDone done(String name, int price, int minutes) {
        return new ServiceDone(UUID.randomUUID(), UUID.randomUUID(), name, price, minutes, NOW);
    }

    @Test
    void theTotalIsTheAgreedPriceWhenThereIsOne() {
        assertThat(ServiceAttachmentRules.total(25000, 30000, List.of(done("Braids", 40000, 240)))).isEqualTo(25000);
        assertThat(ServiceAttachmentRules.total(0, 30000, List.of())).isZero();
    }

    @Test
    void withoutAnAgreedPriceTheTotalIsTheSumOfTheAttachedServices() {
        var attached = List.of(done("Braids", 40000, 240), done("Takedown", 5000, 60));

        assertThat(ServiceAttachmentRules.total(null, 30000, attached)).isEqualTo(45000);
    }

    @Test
    void withNothingAttachedTheTotalIsThePriceOfWhatWasBooked() {
        assertThat(ServiceAttachmentRules.total(null, 30000, List.of())).isEqualTo(30000);
        assertThat(ServiceAttachmentRules.total(null, 0, List.of())).isZero();
    }

    @Test
    void aFutureConfirmedAppointmentIsOfferedTheSumOfTheDurations() {
        var proposal = ServiceAttachmentRules.proposeLength(AppointmentStatus.CONFIRMED, START, END, NOW,
                List.of(done("Braids", 40000, 240), done("Takedown", 5000, 60)));

        assertThat(proposal).hasValueSatisfying(p -> {
            assertThat(p.durationMinutes()).isEqualTo(300);
            assertThat(p.endAt()).isEqualTo(START.plusSeconds(300 * 60));
        });
    }

    @Test
    void nothingIsProposedWhenTheLengthWouldNotChange() {
        assertThat(ServiceAttachmentRules.proposeLength(AppointmentStatus.CONFIRMED, START, END, NOW, List.of(done("Braids", 1, 360)))).isEmpty();
    }

    @Test
    void nothingIsProposedWhenNothingIsAttached() {
        assertThat(ServiceAttachmentRules.proposeLength(AppointmentStatus.CONFIRMED, START, END, NOW, List.of())).isEmpty();
    }

    @Test
    void aCompletedPastCancelledOrNoShowAppointmentNeverTouchesTheCalendar() {
        var attached = List.of(done("Braids", 40000, 240));

        assertThat(ServiceAttachmentRules.proposeLength(AppointmentStatus.COMPLETED, START, END, NOW, attached)).isEmpty();
        assertThat(ServiceAttachmentRules.proposeLength(AppointmentStatus.CANCELLED, START, END, NOW, attached)).isEmpty();
        assertThat(ServiceAttachmentRules.proposeLength(AppointmentStatus.NO_SHOW, START, END, NOW, attached)).isEmpty();
        assertThat(ServiceAttachmentRules.proposeLength(AppointmentStatus.CONFIRMED, START, END, START.plusSeconds(60), attached)).isEmpty();
        assertThat(ServiceAttachmentRules.proposeLength(AppointmentStatus.CONFIRMED, START, END, START, attached)).isEmpty();
    }

    @Test
    void anAppointmentWaitingForItsDepositCanAlsoChangeLength() {
        assertThat(ServiceAttachmentRules.proposeLength(AppointmentStatus.AWAITING_PAYMENT, START, END, NOW, List.of(done("Braids", 1, 240)))).isPresent();
    }
}
