package com.tigtech.misslaura.booking.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class CancellationPolicyTest {

    private static final Instant START = Instant.parse("2027-01-05T08:00:00Z");

    @Test
    void canCancelUntilTheNoticeBeforeTheStart() {
        assertThat(CancellationPolicy.blockedReason(AppointmentStatus.CONFIRMED, START,
                Instant.parse("2027-01-04T07:59:59Z"), 24)).isEmpty();
        assertThat(CancellationPolicy.blockedReason(AppointmentStatus.CONFIRMED, START,
                Instant.parse("2027-01-04T08:00:00Z"), 24)).isEmpty();
    }

    @Test
    void cannotCancelInsideTheNoticeWindow() {
        assertThat(CancellationPolicy.blockedReason(AppointmentStatus.CONFIRMED, START,
                Instant.parse("2027-01-04T08:00:01Z"), 24)).get().asString().contains("24 hours");
    }

    @Test
    void zeroNoticeAllowsCancellingUntilTheStart() {
        assertThat(CancellationPolicy.blockedReason(AppointmentStatus.CONFIRMED, START,
                Instant.parse("2027-01-05T07:59:00Z"), 0)).isEmpty();
        assertThat(CancellationPolicy.blockedReason(AppointmentStatus.CONFIRMED, START, START, 0)).isPresent();
    }

    @Test
    void onlyConfirmedAppointmentsCanBeCancelled() {
        Instant early = Instant.parse("2027-01-01T00:00:00Z");
        for (AppointmentStatus status : new AppointmentStatus[]{
                AppointmentStatus.CANCELLED, AppointmentStatus.COMPLETED, AppointmentStatus.NO_SHOW}) {
            assertThat(CancellationPolicy.blockedReason(status, START, early, 24)).isPresent();
        }
        assertThat(CancellationPolicy.blockedReason(AppointmentStatus.CANCELLED, START, early, 24))
                .get().asString().contains("already cancelled");
    }
}
