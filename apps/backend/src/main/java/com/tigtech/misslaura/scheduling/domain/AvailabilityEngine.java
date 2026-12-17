package com.tigtech.misslaura.scheduling.domain;

import com.tigtech.misslaura.catalog.domain.SchedulingMode;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Turns the fixed slots, open windows, overrides, time off and booked appointments of one client group into the
 * free start times of a service.
 *
 * <p>A candidate start comes from the fixed slots of the weekday ({@code FIXED_SLOTS}) or from the slot grid inside
 * an open window ({@code FLEXIBLE}). It is offered when it overlaps no time off and no appointment of the same
 * calendar (including that appointment's buffer), starts at least the minimum notice after {@code now}, and no
 * later than the maximum advance.
 *
 * <p>Times are wall-clock times in the business time zone. Flexible slots step through a window in real elapsed
 * time from its opening, so on a daylight-saving day a window simply has one hour less or more (the clock hour
 * that does not exist yields no slot, the repeated hour yields two).
 */
public final class AvailabilityEngine {

    private AvailabilityEngine() {
    }

    /** Free slots for every date from {@code from} to {@code to}; a date with none maps to an empty list. */
    public static Map<LocalDate, List<Slot>> freeSlots(AvailabilityRequest request) {
        AvailabilityRules rules = request.rules();
        ZoneId zone = rules.zone();
        LocalDate today = request.now().atZone(zone).toLocalDate();
        LocalDate lastBookableDay = today.plusDays(rules.maxAdvanceDays());
        Instant earliestStart = request.now().plus(Duration.ofMinutes(rules.minNoticeMinutes()));

        Map<LocalDate, List<Slot>> result = new TreeMap<>();
        for (LocalDate date = request.from(); !date.isAfter(request.to()); date = date.plusDays(1)) {
            if (date.isAfter(lastBookableDay)) {
                result.put(date, List.of());
                continue;
            }
            result.put(date, slotsForDay(request, date, earliestStart));
        }
        return result;
    }

    private static List<Slot> slotsForDay(AvailabilityRequest request, LocalDate date, Instant earliestStart) {
        Duration service = Duration.ofMinutes(request.durationMinutes());
        TreeSet<Instant> starts = new TreeSet<>();
        for (Instant start : candidateStarts(request, date)) {
            if (!start.isBefore(earliestStart) && isFree(request, start, start.plus(service))) {
                starts.add(start);
            }
        }
        List<Slot> slots = new ArrayList<>(starts.size());
        for (Instant start : starts) {
            slots.add(new Slot(start, start.plus(service)));
        }
        return slots;
    }

    private static List<Instant> candidateStarts(AvailabilityRequest request, LocalDate date) {
        Optional<SlotOverride> override = overrideFor(request, date);
        boolean closed = override.map(SlotOverride::closed).orElse(false);
        List<LocalTime> linkTimes = request.linkStartTimes().get(date);

        if (request.mode() == SchedulingMode.FIXED_SLOTS) {
            List<LocalTime> times;
            if (linkTimes != null) {
                times = linkTimes;
            } else if (closed) {
                times = List.of();
            } else if (override.isPresent()) {
                times = override.get().startTimes();
            } else {
                times = request.fixedSlots().stream().filter(s -> s.day() == date.getDayOfWeek()).map(WeeklyTime::time).toList();
            }
            return fixedStarts(request.rules().zone(), date, times);
        }
        if (closed) {
            return List.of();
        }
        return flexibleStarts(request, date);
    }

    /** The override made for the group itself wins over an all-groups one. */
    private static Optional<SlotOverride> overrideFor(AvailabilityRequest request, LocalDate date) {
        SlotOverride allGroups = null;
        for (SlotOverride override : request.overrides()) {
            if (!override.date().equals(date)) {
                continue;
            }
            if (!override.allGroups()) {
                return Optional.of(override);
            }
            allGroups = override;
        }
        return Optional.ofNullable(allGroups);
    }

    private static List<Instant> fixedStarts(ZoneId zone, LocalDate date, List<LocalTime> times) {
        List<Instant> starts = new ArrayList<>();
        for (LocalTime time : times) {
            ZonedDateTime start = date.atTime(time).atZone(zone);
            // A wall-clock time that falls into the spring-forward gap does not exist that day.
            if (start.toLocalTime().equals(time)) {
                starts.add(start.toInstant());
            }
        }
        return starts;
    }

    private static List<Instant> flexibleStarts(AvailabilityRequest request, LocalDate date) {
        AvailabilityRules rules = request.rules();
        ZoneId zone = rules.zone();
        Duration service = Duration.ofMinutes(request.durationMinutes());
        Duration buffer = Duration.ofMinutes(rules.bufferMinutes());
        Duration step = Duration.ofMinutes(rules.slotIntervalMinutes());

        List<Instant> starts = new ArrayList<>();
        for (WeeklyRange window : request.openWindows()) {
            if (window.day() != date.getDayOfWeek()) {
                continue;
            }
            Instant opening = date.atTime(window.start()).atZone(zone).toInstant();
            Instant closing = date.atTime(window.end()).atZone(zone).toInstant();
            for (Instant start = opening; ; start = ZonedDateTime.ofInstant(start, zone).plus(step).toInstant()) {
                if (start.plus(service).plus(buffer).isAfter(closing)) {
                    break;
                }
                starts.add(start);
            }
        }
        return starts;
    }

    /**
     * A booked appointment keeps its buffer after it, and the new service needs its own buffer before the next
     * one, so both sides are widened by the buffer. Time off only has to stay clear of the service itself.
     */
    private static boolean isFree(AvailabilityRequest request, Instant start, Instant serviceEnd) {
        Duration buffer = Duration.ofMinutes(request.rules().bufferMinutes());
        Instant endWithBuffer = serviceEnd.plus(buffer);
        for (TimeRange block : request.blocks()) {
            if (block.overlaps(start, serviceEnd)) {
                return false;
            }
        }
        for (TimeRange booked : request.appointments()) {
            if (booked.start().isBefore(endWithBuffer) && start.isBefore(booked.end().plus(buffer))) {
                return false;
            }
        }
        return true;
    }
}
