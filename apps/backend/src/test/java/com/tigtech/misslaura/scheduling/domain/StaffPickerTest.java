package com.tigtech.misslaura.scheduling.domain;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StaffPickerTest {

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private static final Instant NINE = Instant.parse("2027-01-05T08:00:00Z"); // Tuesday 09:00 Warsaw
    private static final Instant ELEVEN = NINE.plus(Duration.ofHours(2));

    private static StaffView staff(String name, List<WeeklyRange> hours) {
        return new StaffView(UUID.randomUUID(), name, "#2563eb", true, 0, true, Set.of(), hours);
    }

    @Test
    void withoutStaffAnyOverlapTakesTheTime() {
        var booked = List.of(new BookedTime(NINE, ELEVEN));
        assertThat(StaffPicker.pick(booked, false, List.of(), NINE, ELEVEN, Duration.ZERO, WARSAW, true)).isEmpty();
        assertThat(StaffPicker.pick(List.of(), false, List.of(), NINE, ELEVEN, Duration.ZERO, WARSAW, true)).contains(Placement.NO_STAFF);
    }

    @Test
    void anAppointmentWithoutStaffStillTakesOnePerson() {
        var ana = staff("Ana", List.of());
        var bia = staff("Bia", List.of());
        var unassigned = List.of(new BookedTime(NINE, ELEVEN));
        assertThat(StaffPicker.pick(unassigned, true, List.of(ana, bia), NINE, ELEVEN, Duration.ZERO, WARSAW, true))
                .contains(new Placement(ana.id()));
        assertThat(StaffPicker.pick(unassigned, true, List.of(ana), NINE, ELEVEN, Duration.ZERO, WARSAW, true)).isEmpty();
    }

    @Test
    void theBufferKeepsTheSameStaffMemberApart() {
        var ana = staff("Ana", List.of());
        var booked = List.of(new BookedTime(NINE.minus(Duration.ofHours(2)), NINE, ana.id()));
        assertThat(StaffPicker.pick(booked, true, List.of(ana), NINE, ELEVEN, Duration.ofMinutes(15), WARSAW, true)).isEmpty();
        assertThat(StaffPicker.pick(booked, true, List.of(ana), NINE, ELEVEN, Duration.ZERO, WARSAW, true)).contains(new Placement(ana.id()));
    }

    @Test
    void ownHoursMustCoverTheWholeVisitUnlessTheOwnerDecides() {
        var mornings = staff("Ana", List.of(new WeeklyRange(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(10, 0))));
        assertThat(StaffPicker.pick(List.of(), true, List.of(mornings), NINE, ELEVEN, Duration.ZERO, WARSAW, true)).isEmpty();
        assertThat(StaffPicker.pick(List.of(), true, List.of(mornings), NINE, ELEVEN, Duration.ZERO, WARSAW, false))
                .contains(new Placement(mornings.id()));
    }
}
