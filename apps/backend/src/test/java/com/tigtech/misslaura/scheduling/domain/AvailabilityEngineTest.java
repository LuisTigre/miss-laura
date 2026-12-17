package com.tigtech.misslaura.scheduling.domain;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvailabilityEngineTest {

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);
    private static final Instant LONG_BEFORE = Instant.parse("2026-12-01T00:00:00Z");

    private static WeeklyRange hours(DayOfWeek day, String start, String end) {
        return new WeeklyRange(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    private static Instant warsaw(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(WARSAW).toInstant();
    }

    private static TimeRange range(String localStart, String localEnd) {
        return new TimeRange(warsaw(localStart), warsaw(localEnd));
    }

    private static AvailabilityRules rules(int interval, int buffer) {
        return new AvailabilityRules(WARSAW, interval, buffer, 0, 400);
    }

    private static Map<LocalDate, List<Slot>> slots(LocalDate day, int duration, List<WeeklyRange> weekly,
                                                    List<TimeRange> blocks, List<TimeRange> booked,
                                                    AvailabilityRules rules, Instant now) {
        return AvailabilityEngine.freeSlots(new AvailabilityRequest(day, day, duration, weekly, blocks, booked, rules, now));
    }

    private static List<String> localTimes(List<Slot> slots) {
        return slots.stream()
                .map(s -> ZonedDateTime.ofInstant(s.start(), WARSAW).toLocalTime().toString())
                .toList();
    }

    @Test
    void normalDayStepsThroughTheWorkingRangeOnTheSlotGrid() {
        var result = slots(MONDAY, 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00")),
                List.of(), List.of(), rules(30, 0), LONG_BEFORE);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("09:00", "09:30", "10:00", "10:30", "11:00");
    }

    @Test
    void slotCarriesItsEndWithoutTheBuffer() {
        var result = slots(MONDAY, 45, List.of(hours(DayOfWeek.MONDAY, "09:00", "10:30")),
                List.of(), List.of(), rules(60, 15), LONG_BEFORE);

        Slot slot = result.get(MONDAY).get(0);
        assertThat(slot.start()).isEqualTo(warsaw("2027-01-04T09:00"));
        assertThat(slot.end()).isEqualTo(warsaw("2027-01-04T09:45"));
    }

    @Test
    void twoRangesWithALunchBreakGiveNoSlotsInTheBreak() {
        var result = slots(MONDAY, 60,
                List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00"), hours(DayOfWeek.MONDAY, "13:00", "15:00")),
                List.of(), List.of(), rules(60, 0), LONG_BEFORE);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("09:00", "10:00", "11:00", "13:00", "14:00");
    }

    @Test
    void aServiceThatDoesNotFitBeforeClosingIsNotOffered() {
        var result = slots(MONDAY, 90, List.of(hours(DayOfWeek.MONDAY, "09:00", "11:00")),
                List.of(), List.of(), rules(30, 0), LONG_BEFORE);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("09:00", "09:30");
    }

    @Test
    void theBufferMustFitBeforeClosingToo() {
        var result = slots(MONDAY, 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "11:00")),
                List.of(), List.of(), rules(30, 15), LONG_BEFORE);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("09:00", "09:30");
    }

    @Test
    void aBlockInTheMiddleOfTheDayRemovesOverlappingSlots() {
        var result = slots(MONDAY, 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "14:00")),
                List.of(range("2027-01-04T11:00", "2027-01-04T12:00")), List.of(), rules(60, 0), LONG_BEFORE);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("09:00", "10:00", "12:00", "13:00");
    }

    @Test
    void aSlotMayEndExactlyWhereABlockStarts() {
        var result = slots(MONDAY, 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00")),
                List.of(range("2027-01-04T10:00", "2027-01-04T11:00")), List.of(), rules(30, 0), LONG_BEFORE);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("09:00", "11:00");
    }

    @Test
    void anExistingAppointmentAndItsBufferBlockNeighbouringSlots() {
        var booked = List.of(range("2027-01-04T11:00", "2027-01-04T12:00"));

        var result = slots(MONDAY, 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "16:00")),
                List.of(), booked, rules(15, 30), LONG_BEFORE);

        // 30 minutes of buffer on both sides: a new 60 minute service must end by 10:30 or start from 12:30.
        assertThat(localTimes(result.get(MONDAY))).containsExactly(
                "09:00", "09:15", "09:30", "12:30", "12:45", "13:00", "13:15", "13:30", "13:45", "14:00", "14:15", "14:30");
    }

    @Test
    void withoutABufferAppointmentsMayTouch() {
        var booked = List.of(range("2027-01-04T10:00", "2027-01-04T11:00"));

        var result = slots(MONDAY, 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00")),
                List.of(), booked, rules(60, 0), LONG_BEFORE);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("09:00", "11:00");
    }

    @Test
    void minimumNoticeCutsOffThisMorning() {
        // 08:30 Warsaw on Monday with 12 hours of notice: nothing that day, normal hours from Tuesday.
        Instant now = warsaw("2027-01-04T08:30");
        var rules = new AvailabilityRules(WARSAW, 60, 0, 12 * 60, 60);
        var weekly = List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00"), hours(DayOfWeek.TUESDAY, "09:00", "12:00"));

        var result = AvailabilityEngine.freeSlots(new AvailabilityRequest(
                MONDAY, MONDAY.plusDays(1), 60, weekly, List.of(), List.of(), rules, now));

        assertThat(result.get(MONDAY)).isEmpty();
        assertThat(localTimes(result.get(MONDAY.plusDays(1)))).containsExactly("09:00", "10:00", "11:00");
    }

    @Test
    void minimumNoticeKeepsASlotThatStartsExactlyAtTheLimit() {
        Instant now = warsaw("2027-01-04T07:00");
        var rules = new AvailabilityRules(WARSAW, 60, 0, 120, 60);

        var result = slots(MONDAY, 60, List.of(hours(DayOfWeek.MONDAY, "08:00", "11:00")),
                List.of(), List.of(), rules, now);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("09:00", "10:00");
    }

    @Test
    void aSlotInThePastIsNeverOffered() {
        Instant now = warsaw("2027-01-04T10:30");

        var result = slots(MONDAY, 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "13:00")),
                List.of(), List.of(), rules(60, 0), now);

        assertThat(localTimes(result.get(MONDAY))).containsExactly("11:00", "12:00");
    }

    @Test
    void maximumAdvanceStopsBookingsBeyondTheLastDay() {
        Instant now = warsaw("2027-01-04T07:00");
        var rules = new AvailabilityRules(WARSAW, 60, 0, 0, 2);
        var weekly = List.of(
                hours(DayOfWeek.MONDAY, "09:00", "10:00"), hours(DayOfWeek.TUESDAY, "09:00", "10:00"),
                hours(DayOfWeek.WEDNESDAY, "09:00", "10:00"), hours(DayOfWeek.THURSDAY, "09:00", "10:00"));

        var result = AvailabilityEngine.freeSlots(new AvailabilityRequest(
                MONDAY, MONDAY.plusDays(3), 60, weekly, List.of(), List.of(), rules, now));

        assertThat(result.get(MONDAY)).hasSize(1);
        assertThat(result.get(MONDAY.plusDays(1))).hasSize(1);
        assertThat(result.get(MONDAY.plusDays(2))).hasSize(1);
        assertThat(result.get(MONDAY.plusDays(3))).isEmpty();
    }

    @Test
    void aDayWithNoWorkingHoursHasNoSlots() {
        LocalDate sunday = LocalDate.of(2027, 1, 3);

        var result = slots(sunday, 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "17:00")),
                List.of(), List.of(), rules(30, 0), LONG_BEFORE);

        assertThat(result).containsKey(sunday);
        assertThat(result.get(sunday)).isEmpty();
    }

    @Test
    void everyDateInTheRangeIsPresentInTheResult() {
        var result = AvailabilityEngine.freeSlots(new AvailabilityRequest(
                MONDAY, MONDAY.plusDays(6), 60, List.of(hours(DayOfWeek.MONDAY, "09:00", "10:00")),
                List.of(), List.of(), rules(60, 0), LONG_BEFORE));

        assertThat(result).hasSize(7);
        assertThat(result.keySet()).first().isEqualTo(MONDAY);
    }

    @Test
    void workingHoursFollowTheWallClockAcrossTheSpringChange() {
        LocalDate winterDay = LocalDate.of(2027, 3, 27);
        LocalDate summerDay = LocalDate.of(2027, 3, 29);
        var weekly = List.of(hours(DayOfWeek.SATURDAY, "09:00", "10:00"), hours(DayOfWeek.MONDAY, "09:00", "10:00"));

        var before = slots(winterDay, 60, weekly, List.of(), List.of(), rules(60, 0), LONG_BEFORE);
        var after = slots(summerDay, 60, weekly, List.of(), List.of(), rules(60, 0), LONG_BEFORE);

        assertThat(before.get(winterDay).get(0).start()).isEqualTo(Instant.parse("2027-03-27T08:00:00Z"));
        assertThat(after.get(summerDay).get(0).start()).isEqualTo(Instant.parse("2027-03-29T07:00:00Z"));
    }

    @Test
    void springForwardDayLosesTheHourThatDoesNotExist() {
        LocalDate changeDay = LocalDate.of(2027, 3, 28);

        var result = slots(changeDay, 60, List.of(hours(DayOfWeek.SUNDAY, "01:00", "05:00")),
                List.of(), List.of(), rules(60, 0), LONG_BEFORE);

        // 02:00 does not exist: the range is three real hours long.
        assertThat(result.get(changeDay)).extracting(Slot::start).containsExactly(
                Instant.parse("2027-03-28T00:00:00Z"),
                Instant.parse("2027-03-28T01:00:00Z"),
                Instant.parse("2027-03-28T02:00:00Z"));
        assertThat(localTimes(result.get(changeDay))).containsExactly("01:00", "03:00", "04:00");
    }

    @Test
    void aSpringForwardServiceDoesNotFitIntoTheMissingHour() {
        LocalDate changeDay = LocalDate.of(2027, 3, 28);

        var result = slots(changeDay, 120, List.of(hours(DayOfWeek.SUNDAY, "01:00", "04:00")),
                List.of(), List.of(), rules(60, 0), LONG_BEFORE);

        // 01:00 to 04:00 is only two real hours, so exactly one 120 minute slot fits.
        assertThat(localTimes(result.get(changeDay))).containsExactly("01:00");
    }

    @Test
    void fallBackDayHasTheRepeatedHourTwice() {
        LocalDate changeDay = LocalDate.of(2027, 10, 31);

        var result = slots(changeDay, 60, List.of(hours(DayOfWeek.SUNDAY, "01:00", "05:00")),
                List.of(), List.of(), rules(60, 0), LONG_BEFORE);

        // 02:00 happens twice: the range is five real hours long.
        assertThat(result.get(changeDay)).extracting(Slot::start).containsExactly(
                Instant.parse("2027-10-30T23:00:00Z"),
                Instant.parse("2027-10-31T00:00:00Z"),
                Instant.parse("2027-10-31T01:00:00Z"),
                Instant.parse("2027-10-31T02:00:00Z"),
                Instant.parse("2027-10-31T03:00:00Z"));
    }

    @Test
    void normalWorkingHoursOnFallBackDayStartAtTheLocalNineOClock() {
        LocalDate changeDay = LocalDate.of(2027, 10, 31);

        var result = slots(changeDay, 60, List.of(hours(DayOfWeek.SUNDAY, "09:00", "11:00")),
                List.of(), List.of(), rules(60, 0), LONG_BEFORE);

        assertThat(result.get(changeDay)).extracting(Slot::start).containsExactly(
                Instant.parse("2027-10-31T08:00:00Z"), Instant.parse("2027-10-31T09:00:00Z"));
    }

    @Test
    void minimumNoticeCountsRealElapsedTimeAcrossTheSpringChange() {
        // Saturday 22:00 Warsaw is 21:00Z; 12 hours of notice end at 09:00Z, which is 11:00 on Sunday after the change.
        Instant now = Instant.parse("2027-03-27T21:00:00Z");
        var rules = new AvailabilityRules(WARSAW, 60, 0, 12 * 60, 60);
        LocalDate changeDay = LocalDate.of(2027, 3, 28);

        var result = slots(changeDay, 60, List.of(hours(DayOfWeek.SUNDAY, "08:00", "13:00")),
                List.of(), List.of(), rules, now);

        assertThat(localTimes(result.get(changeDay))).containsExactly("11:00", "12:00");
    }

    @Test
    void withoutMinNoticeKeepsEverythingElse() {
        var rules = new AvailabilityRules(WARSAW, 15, 10, 720, 30).withoutMinNotice();

        assertThat(rules.minNoticeMinutes()).isZero();
        assertThat(rules.bufferMinutes()).isEqualTo(10);
        assertThat(rules.maxAdvanceDays()).isEqualTo(30);
    }

    @Test
    void rejectsAnInvertedDateRange() {
        assertThatThrownBy(() -> new AvailabilityRequest(MONDAY, MONDAY.minusDays(1), 60,
                List.of(), List.of(), List.of(), rules(15, 0), LONG_BEFORE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static List<String> withExceptions(LocalDate day, int duration, List<WeeklyRange> weekly,
                                               List<AvailabilityException> exceptions) {
        var result = AvailabilityEngine.freeSlots(new AvailabilityRequest(
                day, day, duration, weekly, exceptions, List.of(), List.of(), rules(60, 0), LONG_BEFORE));
        return localTimes(result.get(day));
    }

    private static LocalTime time(String value) {
        return LocalTime.parse(value);
    }

    @Test
    void aDayOffRemovesTheWeeklyHoursOfThatDateOnly() {
        var weekly = List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00"));

        assertThat(withExceptions(MONDAY, 60, weekly, List.of(AvailabilityException.dayOff(MONDAY)))).isEmpty();
        assertThat(withExceptions(MONDAY.plusDays(7), 60, weekly, List.of(AvailabilityException.dayOff(MONDAY))))
                .containsExactly("09:00", "10:00", "11:00");
    }

    @Test
    void customHoursReplaceTheWeeklyHoursOfThatDate() {
        var weekly = List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00"));
        var custom = List.of(AvailabilityException.customHours(MONDAY, time("14:00"), time("16:00")));

        assertThat(withExceptions(MONDAY, 60, weekly, custom)).containsExactly("14:00", "15:00");
    }

    @Test
    void severalCustomRangesMakeALunchBreakOnThatDate() {
        var weekly = List.of(hours(DayOfWeek.MONDAY, "09:00", "18:00"));
        var custom = List.of(
                AvailabilityException.customHours(MONDAY, time("09:00"), time("11:00")),
                AvailabilityException.customHours(MONDAY, time("15:00"), time("17:00")));

        assertThat(withExceptions(MONDAY, 60, weekly, custom)).containsExactly("09:00", "10:00", "15:00", "16:00");
    }

    @Test
    void anExtraShiftIsAddedToTheWeeklyHours() {
        var weekly = List.of(hours(DayOfWeek.MONDAY, "09:00", "11:00"));
        var extra = List.of(AvailabilityException.extraShift(MONDAY, time("16:00"), time("18:00")));

        assertThat(withExceptions(MONDAY, 60, weekly, extra)).containsExactly("09:00", "10:00", "16:00", "17:00");
    }

    @Test
    void anExtraShiftOpensADayThatIsNormallyClosed() {
        var weekly = List.of(hours(DayOfWeek.MONDAY, "09:00", "11:00"));
        var sunday = MONDAY.minusDays(1);
        var extra = List.of(AvailabilityException.extraShift(sunday, time("10:00"), time("12:00")));

        assertThat(withExceptions(sunday, 60, weekly, extra)).containsExactly("10:00", "11:00");
    }

    @Test
    void anExtraShiftIsAddedOnTopOfCustomHours() {
        var weekly = List.of(hours(DayOfWeek.MONDAY, "09:00", "18:00"));
        var exceptions = List.of(
                AvailabilityException.customHours(MONDAY, time("10:00"), time("11:00")),
                AvailabilityException.extraShift(MONDAY, time("17:00"), time("18:00")));

        assertThat(withExceptions(MONDAY, 60, weekly, exceptions)).containsExactly("10:00", "17:00");
    }

    @Test
    void aDayOffWinsOverEverythingElseOnThatDate() {
        var weekly = List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00"));
        var exceptions = List.of(
                AvailabilityException.extraShift(MONDAY, time("14:00"), time("16:00")),
                AvailabilityException.customHours(MONDAY, time("13:00"), time("15:00")),
                AvailabilityException.dayOff(MONDAY));

        assertThat(withExceptions(MONDAY, 60, weekly, exceptions)).isEmpty();
    }

    @Test
    void overlappingRangesAreMergedAndTouchingRangesStaySeparate() {
        var base = WorkingSchedule.weeklyOnly(List.of(hours(DayOfWeek.MONDAY, "09:00", "12:00")));
        var overlapping = new WorkingSchedule(base.weekly(), List.of(AvailabilityException.extraShift(MONDAY, time("11:00"), time("14:00"))));
        var touching = new WorkingSchedule(base.weekly(), List.of(AvailabilityException.extraShift(MONDAY, time("12:00"), time("14:00"))));

        assertThat(overlapping.rangesOn(MONDAY)).containsExactly(new DayRange(time("09:00"), time("14:00")));
        assertThat(touching.rangesOn(MONDAY)).containsExactly(
                new DayRange(time("09:00"), time("12:00")), new DayRange(time("12:00"), time("14:00")));
    }

    @Test
    void exceptionsAreInvalidWithoutProperHours() {
        assertThatThrownBy(() -> new AvailabilityException(null, null, MONDAY, ExceptionKind.CUSTOM_HOURS, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AvailabilityException.extraShift(MONDAY, time("12:00"), time("12:00")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AvailabilityException(null, null, MONDAY, ExceptionKind.DAY_OFF, time("09:00"), time("10:00"), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
