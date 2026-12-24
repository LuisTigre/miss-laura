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

/**
 * Turns the fixed slots, open windows, overrides, time off and booked appointments of one client group into the
 * free start times of a service.
 *
 * <p>A candidate comes from the fixed slots of the weekday ({@code FIXED_SLOTS}: a range, held whole by a booking) or
 * from the slot grid inside an open window ({@code FLEXIBLE}: the service's own length). It is offered when it overlaps
 * no time off, someone is free to take it on that calendar ({@link StaffPicker}; appointments count with their
 * buffer), it starts at least the minimum notice after {@code now}, and no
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
        // One slot per start: a fixed slot and a start from an override never meet on the same day, so the first wins.
        TreeMap<Instant, Slot> free = new TreeMap<>();
        for (Slot candidate : candidates(request, date)) {
            if (candidate.start().isBefore(earliestStart) || free.containsKey(candidate.start())) {
                continue;
            }
            placement(request, candidate.start(), candidate.end())
                    .ifPresent(p -> free.put(candidate.start(), new Slot(candidate.start(), candidate.end(), p.staffId())));
        }
        return List.copyOf(free.values());
    }

    private static List<Slot> candidates(AvailabilityRequest request, LocalDate date) {
        Optional<SlotOverride> override = overrideFor(request, date);
        boolean closed = override.map(SlotOverride::closed).orElse(false);
        List<LocalTime> linkTimes = request.linkStartTimes().get(date);
        ZoneId zone = request.rules().zone();
        Duration service = Duration.ofMinutes(request.durationMinutes());

        if (request.mode() == SchedulingMode.FIXED_SLOTS) {
            if (linkTimes != null) {
                return startsLasting(zone, date, linkTimes, service);
            }
            if (closed) {
                return List.of();
            }
            if (override.isPresent()) {
                return startsLasting(zone, date, override.get().startTimes(), service);
            }
            return weeklySlots(zone, date, request.fixedSlots());
        }
        if (closed) {
            return List.of();
        }
        if (linkTimes != null) {
            return startsLasting(zone, date, linkTimes, service);
        }
        if (override.isPresent()) {
            return startsLasting(zone, date, override.get().startTimes(), service);
        }
        return flexibleStarts(request, date).stream().map(start -> new Slot(start, start.plus(service))).toList();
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

    /** Start times that come without an end hold the requested duration. */
    private static List<Slot> startsLasting(ZoneId zone, LocalDate date, List<LocalTime> times, Duration length) {
        List<Slot> slots = new ArrayList<>();
        for (LocalTime time : times) {
            existingInstant(zone, date, time).ifPresent(start -> slots.add(new Slot(start, start.plus(length))));
        }
        return slots;
    }

    /** The weekly fixed slots of the date's weekday; a booking on one holds the whole range. */
    private static List<Slot> weeklySlots(ZoneId zone, LocalDate date, List<WeeklyRange> ranges) {
        List<Slot> slots = new ArrayList<>();
        for (WeeklyRange range : ranges) {
            if (range.day() != date.getDayOfWeek()) {
                continue;
            }
            Optional<Instant> start = existingInstant(zone, date, range.start());
            Instant end = date.atTime(range.end()).atZone(zone).toInstant();
            if (start.isPresent() && end.isAfter(start.get())) {
                slots.add(new Slot(start.get(), end));
            }
        }
        return slots;
    }

    /** A wall-clock time that falls into the spring-forward gap does not exist that day. */
    private static Optional<Instant> existingInstant(ZoneId zone, LocalDate date, LocalTime time) {
        ZonedDateTime start = date.atTime(time).atZone(zone);
        return start.toLocalTime().equals(time) ? Optional.of(start.toInstant()) : Optional.empty();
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
     * Time off closes everyone and only has to stay clear of the service itself. A booked appointment keeps its buffer
     * after it, and the new service needs its own buffer before the next one (see {@link StaffPicker}).
     */
    private static Optional<Placement> placement(AvailabilityRequest request, Instant start, Instant serviceEnd) {
        for (TimeRange block : request.blocks()) {
            if (block.overlaps(start, serviceEnd)) {
                return Optional.empty();
            }
        }
        return StaffPicker.pick(request.appointments(), request.staffInUse(), request.staff(), start, serviceEnd,
                Duration.ofMinutes(request.rules().bufferMinutes()), request.rules().zone(), true);
    }
}
