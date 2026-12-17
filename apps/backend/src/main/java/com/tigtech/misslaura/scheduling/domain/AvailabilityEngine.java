package com.tigtech.misslaura.scheduling.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Turns working hours (weekly base schedule plus date exceptions), blocked times and booked appointments into the free start times of a service.
 *
 * <p>Working hours are wall-clock times in the business time zone. Slots step through a working range in
 * real elapsed time from its opening, so on a daylight-saving day a range simply has one hour less or more
 * (the clock hour that does not exist yields no slot, the repeated hour yields two).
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
        AvailabilityRules rules = request.rules();
        ZoneId zone = rules.zone();
        Duration service = Duration.ofMinutes(request.durationMinutes());
        Duration buffer = Duration.ofMinutes(rules.bufferMinutes());
        Duration step = Duration.ofMinutes(rules.slotIntervalMinutes());

        WorkingSchedule schedule = request.schedule();
        TreeSet<Instant> starts = new TreeSet<>();
        for (DayRange range : schedule.rangesOn(date)) {
            Instant opening = date.atTime(range.start()).atZone(zone).toInstant();
            Instant closing = closingOf(date, range, zone);
            for (Instant start = opening; ; start = ZonedDateTime.ofInstant(start, zone).plus(step).toInstant()) {
                Instant serviceEnd = start.plus(service);
                if (serviceEnd.plus(buffer).isAfter(closing)) {
                    break;
                }
                if (!start.isBefore(earliestStart) && isFree(request, start, serviceEnd, buffer)) {
                    starts.add(start);
                }
            }
        }

        List<Slot> slots = new ArrayList<>(starts.size());
        for (Instant start : starts) {
            slots.add(new Slot(start, start.plus(service)));
        }
        return slots;
    }

    private static Instant closingOf(LocalDate date, DayRange range, ZoneId zone) {
        return date.atTime(range.end()).atZone(zone).toInstant();
    }

    /**
     * A booked appointment keeps its buffer after it, and the new service needs its own buffer before the next
     * one, so both sides are widened by the buffer. A block only has to stay clear of the service itself.
     */
    private static boolean isFree(AvailabilityRequest request, Instant start, Instant serviceEnd, Duration buffer) {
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
