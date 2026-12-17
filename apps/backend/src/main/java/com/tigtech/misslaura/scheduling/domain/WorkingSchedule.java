package com.tigtech.misslaura.scheduling.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The effective working hours of one staff member: the fixed weekly base schedule, adjusted by date-specific
 * exceptions. Nothing is stored per week; the hours of any date are worked out here.
 *
 * <p>For a date, in this order:
 * <ol>
 *   <li>a {@link ExceptionKind#DAY_OFF} closes the day, whatever else is set;</li>
 *   <li>{@link ExceptionKind#CUSTOM_HOURS} replace the weekly hours of that date;</li>
 *   <li>otherwise the weekly hours of that weekday apply;</li>
 *   <li>{@link ExceptionKind#EXTRA_SHIFT}s are added on top (so a closed Sunday can still get a shift).</li>
 * </ol>
 * Ranges that overlap are merged into one; ranges that only touch stay separate.
 */
public record WorkingSchedule(List<WeeklyRange> weekly, List<AvailabilityException> exceptions) {

    public WorkingSchedule {
        weekly = List.copyOf(weekly);
        exceptions = List.copyOf(exceptions);
    }

    public static WorkingSchedule weeklyOnly(List<WeeklyRange> weekly) {
        return new WorkingSchedule(weekly, List.of());
    }

    /** The working ranges of {@code date}, in order and without overlaps. */
    public List<DayRange> rangesOn(LocalDate date) {
        List<AvailabilityException> today = exceptions.stream().filter(e -> e.date().equals(date)).toList();
        if (today.stream().anyMatch(e -> e.kind() == ExceptionKind.DAY_OFF)) {
            return List.of();
        }

        List<DayRange> ranges = new ArrayList<>();
        List<AvailabilityException> custom = today.stream().filter(e -> e.kind() == ExceptionKind.CUSTOM_HOURS).toList();
        if (custom.isEmpty()) {
            weekly.stream()
                    .filter(w -> w.day() == date.getDayOfWeek())
                    .forEach(w -> ranges.add(new DayRange(w.start(), w.end())));
        } else {
            custom.forEach(e -> ranges.add(e.range()));
        }
        today.stream().filter(e -> e.kind() == ExceptionKind.EXTRA_SHIFT).forEach(e -> ranges.add(e.range()));
        return merge(ranges);
    }

    private static List<DayRange> merge(List<DayRange> ranges) {
        List<DayRange> sorted = ranges.stream().sorted(Comparator.comparing(DayRange::start)).toList();
        List<DayRange> merged = new ArrayList<>();
        for (DayRange range : sorted) {
            DayRange last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && range.start().isBefore(last.end())) {
                if (range.end().isAfter(last.end())) {
                    merged.set(merged.size() - 1, new DayRange(last.start(), range.end()));
                }
            } else {
                merged.add(range);
            }
        }
        return merged;
    }
}
