package com.tigtech.misslaura.scheduling.domain;

import com.tigtech.misslaura.catalog.domain.SchedulingMode;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Fixed slots, open windows for flexible services, overrides, time off and per-calendar occupancy. */
class FixedSlotEngineTest {

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);
    private static final LocalDate SATURDAY = LocalDate.of(2027, 1, 9);
    private static final Instant LONG_BEFORE = Instant.parse("2026-12-01T00:00:00Z");
    private static final int SIX_HOURS = 360;

    private static LocalTime t(String time) {
        return LocalTime.parse(time);
    }

    private static Instant warsaw(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(WARSAW).toInstant();
    }

    private static TimeRange range(String start, String end) {
        return new TimeRange(warsaw(start), warsaw(end));
    }

    private static AvailabilityRules rules(int buffer, int minNotice, int maxAdvance) {
        return new AvailabilityRules(WARSAW, 30, buffer, minNotice, maxAdvance);
    }

    /** A fixed slot that lasts six hours, or until just before midnight. */
    private static WeeklyRange slot(DayOfWeek day, String start) {
        LocalTime from = t(start);
        LocalTime sixHoursLater = from.plusHours(6);
        return new WeeklyRange(day, from, sixHoursLater.isAfter(from) ? sixHoursLater : LocalTime.of(23, 59));
    }

    private static List<WeeklyRange> weekdaySlots(String... times) {
        List<WeeklyRange> slots = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
            for (String time : times) {
                slots.add(slot(day, time));
            }
        }
        return slots;
    }

    private static AvailabilityRequest fixed(LocalDate from, LocalDate to, int duration, List<WeeklyRange> slots,
                                             List<SlotOverride> overrides, List<TimeRange> blocks,
                                             List<TimeRange> booked, AvailabilityRules rules, Instant now) {
        return new AvailabilityRequest(from, to, duration, SchedulingMode.FIXED_SLOTS, slots, List.of(), overrides,
                Map.of(), blocks, booked, rules, now);
    }

    private static AvailabilityRequest flexible(LocalDate day, int duration, List<WeeklyRange> windows,
                                                List<TimeRange> booked) {
        return new AvailabilityRequest(day, day, duration, SchedulingMode.FLEXIBLE, List.of(), windows, List.of(),
                Map.of(), List.of(), booked, rules(0, 0, 400), LONG_BEFORE);
    }

    private static List<String> times(List<Slot> slots) {
        return slots.stream().map(s -> ZonedDateTime.ofInstant(s.start(), WARSAW).toLocalTime().toString()).toList();
    }

    private static List<Slot> on(LocalDate day, AvailabilityRequest request) {
        return AvailabilityEngine.freeSlots(request).get(day);
    }

    @Test
    void twoFixedSlotsOnAWeekdayAreOfferedAndAWeekendHasNone() {
        var request = fixed(MONDAY, SATURDAY, SIX_HOURS, weekdaySlots("10:00", "16:30"), List.of(), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE);

        var result = AvailabilityEngine.freeSlots(request);

        assertThat(times(result.get(MONDAY))).containsExactly("10:00", "16:30");
        assertThat(times(result.get(MONDAY.plusDays(4)))).containsExactly("10:00", "16:30");
        assertThat(result.get(SATURDAY)).isEmpty();
    }

    @Test
    void aFixedSlotIsOfferedAsItsWholeRangeWhateverTheServiceLength() {
        var slots = List.of(new WeeklyRange(DayOfWeek.MONDAY, t("10:00"), t("14:00")),
                new WeeklyRange(DayOfWeek.MONDAY, t("16:30"), t("20:00")));

        var free = on(MONDAY, fixed(MONDAY, MONDAY, 60, slots, List.of(), List.of(), List.of(), rules(0, 0, 400), LONG_BEFORE));

        assertThat(free).containsExactly(
                new Slot(warsaw("2027-01-04T10:00"), warsaw("2027-01-04T14:00")),
                new Slot(warsaw("2027-01-04T16:30"), warsaw("2027-01-04T20:00")));
    }

    @Test
    void aBookingInsideTheRangeTakesTheWholeSlot() {
        var slots = List.of(new WeeklyRange(DayOfWeek.MONDAY, t("10:00"), t("14:00")));
        var booked = List.of(range("2027-01-04T13:00", "2027-01-04T13:30"));

        var free = on(MONDAY, fixed(MONDAY, MONDAY, 60, slots, List.of(), List.of(), booked, rules(0, 0, 400), LONG_BEFORE));

        assertThat(free).isEmpty();
    }

    @Test
    void aStartTimeFromADateOverrideLastsTheRequestedLength() {
        var override = new SlotOverride(MONDAY, false, false, List.of(t("12:00")));

        var free = on(MONDAY, fixed(MONDAY, MONDAY, 90, weekdaySlots("10:00"), List.of(override), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));

        assertThat(free).containsExactly(new Slot(warsaw("2027-01-04T12:00"), warsaw("2027-01-04T13:30")));
    }

    @Test
    void aFixedSlotIsNotOfferedWhenTheServiceOverlapsTheNextOne() {
        // A 6 hour service at 10:00 ends at 16:00; the 16:30 slot is a different appointment.
        var booked = List.of(range("2027-01-04T10:00", "2027-01-04T16:00"));

        var slots = on(MONDAY, fixed(MONDAY, MONDAY, SIX_HOURS, weekdaySlots("10:00", "16:30"), List.of(), List.of(),
                booked, rules(0, 0, 400), LONG_BEFORE));

        assertThat(times(slots)).containsExactly("16:30");
    }

    @Test
    void theGroupCanOpenAWeekendAnotherGroupKeepsClosed() {
        var weekend = new ArrayList<>(weekdaySlots("10:00", "16:30"));
        weekend.add(slot(DayOfWeek.SATURDAY, "11:00"));

        var privileged = on(SATURDAY, fixed(SATURDAY, SATURDAY, 120, weekend, List.of(), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));
        var regular = on(SATURDAY, fixed(SATURDAY, SATURDAY, 120, weekdaySlots("10:00", "16:30"), List.of(), List.of(),
                List.of(), rules(0, 0, 400), LONG_BEFORE));

        assertThat(times(privileged)).containsExactly("11:00");
        assertThat(regular).isEmpty();
    }

    @Test
    void aClosedOverrideClosesTheDayAndItsOpenWindows() {
        var closed = new SlotOverride(MONDAY, true, true, List.of());

        var fixedSlots = on(MONDAY, fixed(MONDAY, MONDAY, 120, weekdaySlots("10:00"), List.of(closed), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));
        var windows = on(MONDAY, new AvailabilityRequest(MONDAY, MONDAY, 60, SchedulingMode.FLEXIBLE, List.of(),
                List.of(new WeeklyRange(DayOfWeek.MONDAY, t("09:00"), t("12:00"))), List.of(closed), Map.of(), List.of(),
                List.of(), rules(0, 0, 400), LONG_BEFORE));

        assertThat(fixedSlots).isEmpty();
        assertThat(windows).isEmpty();
    }

    @Test
    void anOverrideMovesATimeForOneDateOnly() {
        var moved = new SlotOverride(MONDAY, false, false, List.of(t("10:00"), t("15:00")));

        var monday = on(MONDAY, fixed(MONDAY, MONDAY, 120, weekdaySlots("10:00", "16:30"), List.of(moved), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));
        var nextMonday = on(MONDAY.plusDays(7), fixed(MONDAY.plusDays(7), MONDAY.plusDays(7), 120, weekdaySlots("10:00", "16:30"),
                List.of(moved), List.of(), List.of(), rules(0, 0, 400), LONG_BEFORE));

        assertThat(times(monday)).containsExactly("10:00", "15:00");
        assertThat(times(nextMonday)).containsExactly("10:00", "16:30");
    }

    @Test
    void anOverrideCanOpenASaturdayForOneGroup() {
        var open = new SlotOverride(SATURDAY, false, false, List.of(t("12:00")));

        var slots = on(SATURDAY, fixed(SATURDAY, SATURDAY, 120, weekdaySlots("10:00"), List.of(open), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));

        assertThat(times(slots)).containsExactly("12:00");
    }

    @Test
    void anOverrideMadeForTheGroupWinsOverAnAllGroupsOverride() {
        var everyone = new SlotOverride(MONDAY, true, true, List.of());
        var thisGroup = new SlotOverride(MONDAY, false, false, List.of(t("14:00")));

        var slots = on(MONDAY, fixed(MONDAY, MONDAY, 120, weekdaySlots("10:00"), List.of(everyone, thisGroup), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));

        assertThat(times(slots)).containsExactly("14:00");
    }

    @Test
    void groupsOnTheSameCalendarBlockEachOther() {
        // Both groups look at the same calendar occupancy: a slot taken through group A disappears for group B.
        var calendarOccupancy = List.of(range("2027-01-04T10:00", "2027-01-04T16:00"));
        var groupA = weekdaySlots("10:00", "16:30");
        var groupB = weekdaySlots("10:00", "16:30");

        var forA = on(MONDAY, fixed(MONDAY, MONDAY, SIX_HOURS, groupA, List.of(), List.of(), calendarOccupancy, rules(0, 0, 400), LONG_BEFORE));
        var forB = on(MONDAY, fixed(MONDAY, MONDAY, SIX_HOURS, groupB, List.of(), List.of(), calendarOccupancy, rules(0, 0, 400), LONG_BEFORE));

        assertThat(times(forA)).containsExactly("16:30");
        assertThat(times(forB)).containsExactly("16:30");
    }

    @Test
    void groupsOnDifferentCalendarsLeaveEachOthersSlotsFree() {
        var calendarOfA = List.of(range("2027-01-04T10:00", "2027-01-04T16:00"));
        List<TimeRange> calendarOfB = List.of();

        var forA = on(MONDAY, fixed(MONDAY, MONDAY, SIX_HOURS, weekdaySlots("10:00"), List.of(), List.of(), calendarOfA,
                rules(0, 0, 400), LONG_BEFORE));
        var forB = on(MONDAY, fixed(MONDAY, MONDAY, SIX_HOURS, weekdaySlots("10:00"), List.of(), List.of(), calendarOfB,
                rules(0, 0, 400), LONG_BEFORE));

        assertThat(forA).isEmpty();
        assertThat(times(forB)).containsExactly("10:00");
    }

    @Test
    void movingGroupBOntoTheCalendarOfAMakesThemBlockEachOtherAgain() {
        List<TimeRange> separate = List.of();
        var merged = List.of(range("2027-01-04T10:00", "2027-01-04T16:00"));

        var before = on(MONDAY, fixed(MONDAY, MONDAY, SIX_HOURS, weekdaySlots("10:00"), List.of(), List.of(), separate,
                rules(0, 0, 400), LONG_BEFORE));
        var after = on(MONDAY, fixed(MONDAY, MONDAY, SIX_HOURS, weekdaySlots("10:00"), List.of(), List.of(), merged,
                rules(0, 0, 400), LONG_BEFORE));

        assertThat(times(before)).containsExactly("10:00");
        assertThat(after).isEmpty();
    }

    @Test
    void timeOffOfTheWholeBusinessAndOfOneCalendarBothRemoveSlots() {
        // The application hands the engine the business-wide time off plus the time off of the group's calendar.
        var businessWide = List.of(range("2027-01-04T09:00", "2027-01-04T11:00"));
        var calendarOnly = List.of(range("2027-01-04T16:00", "2027-01-04T17:00"));
        var bothApplied = new ArrayList<>(businessWide);
        bothApplied.addAll(calendarOnly);
        var otherCalendar = List.<TimeRange>of();

        assertThat(times(on(MONDAY, fixed(MONDAY, MONDAY, 60, weekdaySlots("10:00", "16:30"), List.of(), businessWide,
                List.of(), rules(0, 0, 400), LONG_BEFORE)))).containsExactly("16:30");
        assertThat(on(MONDAY, fixed(MONDAY, MONDAY, 60, weekdaySlots("10:00", "16:30"), List.of(), bothApplied,
                List.of(), rules(0, 0, 400), LONG_BEFORE))).isEmpty();
        assertThat(times(on(MONDAY, fixed(MONDAY, MONDAY, 60, weekdaySlots("10:00", "16:30"), List.of(), otherCalendar,
                List.of(), rules(0, 0, 400), LONG_BEFORE)))).containsExactly("10:00", "16:30");
    }

    @Test
    void timeOffOverADateRangeClosesEveryDayInIt() {
        var vacation = List.of(range("2027-01-05T00:00", "2027-01-08T00:00"));

        var result = AvailabilityEngine.freeSlots(fixed(MONDAY, MONDAY.plusDays(5), 120, weekdaySlots("10:00"), List.of(), vacation,
                List.of(), rules(0, 0, 400), LONG_BEFORE));

        assertThat(result.get(MONDAY)).hasSize(1);
        assertThat(result.get(MONDAY.plusDays(1))).isEmpty();
        assertThat(result.get(MONDAY.plusDays(2))).isEmpty();
        assertThat(result.get(MONDAY.plusDays(3))).isEmpty();
        assertThat(result.get(MONDAY.plusDays(4))).hasSize(1);
    }

    @Test
    void aSixHourBraidAtTenLeavesAOneHourFlexibleServiceAtFourButNotAtTwelve() {
        var windows = List.of(new WeeklyRange(DayOfWeek.MONDAY, t("09:00"), t("17:00")));
        var braid = List.of(range("2027-01-04T10:00", "2027-01-04T16:00"));

        var slots = times(on(MONDAY, flexible(MONDAY, 60, windows, braid)));

        assertThat(slots).contains("16:00", "09:00").doesNotContain("12:00", "10:00", "15:30", "16:30");
        assertThat(slots).doesNotContain("09:30");
    }

    @Test
    void aFlexibleServiceThatDoesNotFitBeforeTheWindowEndsIsNotOffered() {
        var windows = List.of(new WeeklyRange(DayOfWeek.MONDAY, t("09:00"), t("17:00")));

        var slots = times(on(MONDAY, flexible(MONDAY, 90, windows, List.of())));

        assertThat(slots).contains("15:30").doesNotContain("16:00", "16:30");
    }

    @Test
    void aGroupWithoutOpenWindowsOffersNoFlexibleTimes() {
        assertThat(on(MONDAY, flexible(MONDAY, 60, List.of(), List.of()))).isEmpty();
    }

    @Test
    void aFixedSlotNeedsTheMinimumNotice() {
        Instant now = warsaw("2027-01-03T10:30");

        var slots = on(MONDAY, fixed(MONDAY, MONDAY, 120, weekdaySlots("10:00", "16:30"), List.of(), List.of(), List.of(),
                rules(0, 24 * 60, 400), now));
        var withEnoughNotice = on(MONDAY, fixed(MONDAY, MONDAY, 120, weekdaySlots("10:00", "16:30"), List.of(), List.of(),
                List.of(), rules(0, 24 * 60, 400), warsaw("2027-01-02T10:00")));

        assertThat(times(slots)).containsExactly("16:30");
        assertThat(times(withEnoughNotice)).containsExactly("10:00", "16:30");
    }

    @Test
    void aFixedSlotBeyondTheMaximumAdvanceIsNotOffered() {
        Instant now = warsaw("2027-01-04T07:00");

        var result = AvailabilityEngine.freeSlots(fixed(MONDAY, MONDAY.plusDays(3), 120, weekdaySlots("10:00"), List.of(),
                List.of(), List.of(), rules(0, 0, 2), now));

        assertThat(result.get(MONDAY.plusDays(2))).hasSize(1);
        assertThat(result.get(MONDAY.plusDays(3))).isEmpty();
    }

    @Test
    void theBufferWidensBothSidesOfAnExistingAppointmentForFixedSlots() {
        var booked = List.of(range("2027-01-04T10:00", "2027-01-04T12:00"));

        var slots = on(MONDAY, fixed(MONDAY, MONDAY, 60, weekdaySlots("12:30", "13:30"), List.of(), List.of(), booked,
                rules(60, 0, 400), LONG_BEFORE));

        assertThat(times(slots)).containsExactly("13:30");
    }

    @Test
    void fixedSlotsStayOnTheWallClockAcrossTheSpringChange() {
        LocalDate winter = LocalDate.of(2027, 3, 26);
        LocalDate sunday = LocalDate.of(2027, 3, 28);
        LocalDate summer = LocalDate.of(2027, 3, 29);
        var slots = new ArrayList<>(weekdaySlots("10:00"));
        slots.add(slot(DayOfWeek.SUNDAY, "10:00"));
        slots.add(slot(DayOfWeek.SUNDAY, "02:30"));

        var result = AvailabilityEngine.freeSlots(fixed(winter, summer, 60, slots, List.of(), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));

        assertThat(result.get(winter).get(0).start()).isEqualTo(Instant.parse("2027-03-26T09:00:00Z"));
        assertThat(result.get(summer).get(0).start()).isEqualTo(Instant.parse("2027-03-29T08:00:00Z"));
        // 02:30 on the clock change Sunday does not exist; 10:00 is already summer time.
        assertThat(times(result.get(sunday))).containsExactly("10:00");
        assertThat(result.get(sunday).get(0).start()).isEqualTo(Instant.parse("2027-03-28T08:00:00Z"));
    }

    @Test
    void fixedSlotsStayOnTheWallClockAcrossTheAutumnChange() {
        LocalDate saturday = LocalDate.of(2027, 10, 30);
        LocalDate monday = LocalDate.of(2027, 11, 1);
        var slots = List.of(slot(DayOfWeek.SATURDAY, "10:00"), slot(DayOfWeek.SUNDAY, "10:00"),
                slot(DayOfWeek.MONDAY, "10:00"));

        var result = AvailabilityEngine.freeSlots(fixed(saturday, monday, 60, slots, List.of(), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));

        assertThat(result.get(saturday).get(0).start()).isEqualTo(Instant.parse("2027-10-30T08:00:00Z"));
        assertThat(result.get(LocalDate.of(2027, 10, 31)).get(0).start()).isEqualTo(Instant.parse("2027-10-31T09:00:00Z"));
        assertThat(result.get(monday).get(0).start()).isEqualTo(Instant.parse("2027-11-01T09:00:00Z"));
    }

    @Test
    void aPersonalLinkCanCarryExtraStartTimesForOneDate() {
        var request = new AvailabilityRequest(SATURDAY, SATURDAY, 120, SchedulingMode.FIXED_SLOTS, weekdaySlots("10:00"),
                List.of(), List.of(), Map.of(SATURDAY, List.of(t("14:00"))), List.of(), List.of(), rules(0, 0, 400), LONG_BEFORE);
        var anonymous = fixed(SATURDAY, SATURDAY, 120, weekdaySlots("10:00"), List.of(), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE);

        assertThat(times(on(SATURDAY, request))).containsExactly("14:00");
        assertThat(on(SATURDAY, anonymous)).isEmpty();
    }

    @Test
    void aPersonalLinkSlotStillRespectsOccupancyAndTimeOff() {
        var extra = Map.of(SATURDAY, List.of(t("14:00")));
        var taken = List.of(range("2027-01-09T13:00", "2027-01-09T15:00"));

        var occupied = new AvailabilityRequest(SATURDAY, SATURDAY, 120, SchedulingMode.FIXED_SLOTS, List.of(), List.of(),
                List.of(), extra, List.of(), taken, rules(0, 0, 400), LONG_BEFORE);
        var timeOff = new AvailabilityRequest(SATURDAY, SATURDAY, 120, SchedulingMode.FIXED_SLOTS, List.of(), List.of(),
                List.of(), extra, taken, List.of(), rules(0, 0, 400), LONG_BEFORE);

        assertThat(on(SATURDAY, occupied)).isEmpty();
        assertThat(on(SATURDAY, timeOff)).isEmpty();
    }

    @Test
    void aThirdGroupWithItsOwnSlotsAndNoSpecialCasesWorks() {
        var students = List.of(slot(DayOfWeek.THURSDAY, "18:00"));

        var result = AvailabilityEngine.freeSlots(fixed(MONDAY, MONDAY.plusDays(6), 90, students, List.of(), List.of(), List.of(),
                rules(0, 0, 400), LONG_BEFORE));

        assertThat(times(result.get(LocalDate.of(2027, 1, 7)))).containsExactly("18:00");
        assertThat(result.get(MONDAY)).isEmpty();
    }
}
