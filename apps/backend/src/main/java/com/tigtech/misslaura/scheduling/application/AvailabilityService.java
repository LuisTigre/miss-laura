package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.scheduling.domain.AvailabilityEngine;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.scheduling.domain.AvailabilityRequest;
import com.tigtech.misslaura.scheduling.domain.AvailabilityRules;
import com.tigtech.misslaura.scheduling.domain.BookedTime;
import com.tigtech.misslaura.scheduling.domain.BookedTimeSource;
import com.tigtech.misslaura.scheduling.domain.Placement;
import com.tigtech.misslaura.scheduling.domain.StaffPicker;
import com.tigtech.misslaura.scheduling.domain.StaffView;
import com.tigtech.misslaura.scheduling.domain.BusinessSettings;
import com.tigtech.misslaura.scheduling.domain.Slot;
import com.tigtech.misslaura.scheduling.domain.TimeRange;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.UUID;

/**
 * Loads what the availability engine needs for one group and its calendar, and runs it. Occupancy is per calendar:
 * only appointments and time off of the group's own calendar (and whole-business time off) matter.
 */
@Service
public class AvailabilityService {

    /** Appointments and blocks reach past the asked dates, so the lookup window is a day wider on each side, plus the buffer. */
    private static final Duration BASE_LOOKUP_MARGIN = Duration.ofDays(1);

    private final BusinessSettingsService settingsService;
    private final SlotService slots;
    private final TimeBlockService timeBlocks;
    private final BookingLinkService links;
    private final List<BookedTimeSource> bookedTimeSources;
    private final StaffService staff;
    private final Clock clock;

    public AvailabilityService(BusinessSettingsService settingsService, SlotService slots, TimeBlockService timeBlocks,
                               BookingLinkService links, List<BookedTimeSource> bookedTimeSources, StaffService staff, Clock clock) {
        this.settingsService = settingsService;
        this.slots = slots;
        this.timeBlocks = timeBlocks;
        this.links = links;
        this.bookedTimeSources = bookedTimeSources;
        this.staff = staff;
        this.clock = clock;
    }

    @Transactional
    public Map<LocalDate, List<Slot>> freeSlots(SlotQuery query, LocalDate from, LocalDate to) {
        BusinessSettings settings = settingsService.get();
        ZoneId zone = settings.zone();
        var effective = query.rules();
        AvailabilityRules rules = new AvailabilityRules(zone, settings.slotIntervalMinutes(), effective.bufferMinutes(),
                query.ignoreMinNotice() ? 0 : effective.minNoticeMinutes(), effective.maxAdvanceDays());

        Duration margin = BASE_LOOKUP_MARGIN.plusMinutes(effective.bufferMinutes());
        Instant windowStart = from.atStartOfDay(zone).toInstant().minus(margin);
        Instant windowEnd = to.plusDays(1).atStartOfDay(zone).toInstant().plus(margin);

        List<TimeRange> blocks = timeBlocks.overlappingForCalendar(windowStart, windowEnd, query.calendarId()).stream()
                .map(b -> new TimeRange(b.startAt(), b.endAt()))
                .toList();
        List<BookedTime> booked = new ArrayList<>();
        for (BookedTimeSource source : bookedTimeSources) {
            booked.addAll(source.holdingBetween(query.calendarId(), windowStart, windowEnd, query.excludedAppointmentId()));
        }
        Map<LocalDate, List<LocalTime>> linkTimes = query.linkId() == null ? Map.of() : links.startTimesOf(query.linkId());

        List<WeeklyRange> fixed = slots.fixedSlots(query.groupId());
        // A divided service fills the same hours the owner set on the Availability page, unless the group has its own windows.
        List<WeeklyRange> windows = slots.openWindows(query.groupId());
        return AvailabilityEngine.freeSlots(new AvailabilityRequest(from, to, query.durationMinutes(), query.mode(),
                fixed, windows.isEmpty() ? fixed : windows,
                slots.overridesFor(query.groupId(), from, to), linkTimes, blocks, booked, rules, clock.instant(),
                staff.inUse(), staff.eligible(query.serviceId(), query.staffId())));
    }

    /** The free slot that starts exactly at {@code start}, with its end: a fixed slot ends where its range ends. */
    @Transactional
    public Optional<Slot> freeSlotAt(SlotQuery query, Instant start) {
        ZoneId zone = settingsService.get().zone();
        LocalDate day = start.atZone(zone).toLocalDate();
        return freeSlots(query, day, day).getOrDefault(day, List.of()).stream().filter(slot -> slot.start().equals(start)).findFirst();
    }

    /** True when the service can start exactly at {@code start}. */
    @Transactional
    public boolean isSlotFree(SlotQuery query, Instant start) {
        return freeSlotAt(query, start).isPresent();
    }

    /** True when the time is free for anyone who could take it (see {@link #placeAt}). */
    @Transactional
    public boolean isCalendarFree(UUID calendarId, Instant start, Instant end, int bufferMinutes, UUID excludedAppointmentId) {
        return placeAt(calendarId, start, end, bufferMinutes, excludedAppointmentId, null, null).isPresent();
    }

    /**
     * The owner may book at any custom time, with no slot needed: only time off and other appointments of the
     * calendar (with the buffer) get in the way. With staff members, {@code staffId} asks for that one (even outside
     * their hours: the owner decides); without it, the first free staff member who does the service and works then,
     * else the first free one at all. Empty when nobody can take it.
     */
    @Transactional
    public Optional<Placement> placeAt(UUID calendarId, Instant start, Instant end, int bufferMinutes, UUID excludedAppointmentId,
                                       UUID serviceId, UUID staffId) {
        for (var block : timeBlocks.overlappingForCalendar(start, end, calendarId)) {
            if (block.startAt().isBefore(end) && start.isBefore(block.endAt())) {
                return Optional.empty();
            }
        }
        Instant lookupFrom = start.minus(Duration.ofDays(1));
        Instant lookupTo = end.plus(Duration.ofDays(1));
        List<BookedTime> booked = new ArrayList<>();
        for (BookedTimeSource source : bookedTimeSources) {
            booked.addAll(source.holdingBetween(calendarId, lookupFrom, lookupTo, excludedAppointmentId));
        }
        Duration buffer = Duration.ofMinutes(bufferMinutes);
        boolean inUse = staff.inUse();
        ZoneId zone = settingsService.get().zone();
        if (staffId != null) {
            List<StaffView> one = staff.active().stream().filter(s -> s.id().equals(staffId)).toList();
            if (one.isEmpty()) {
                throw com.tigtech.misslaura.shared.domain.ApplicationException.badRequest("That staff member is not active.");
            }
            return StaffPicker.pick(booked, inUse, one, start, end, buffer, zone, false);
        }
        List<StaffView> eligible = staff.eligible(serviceId, null);
        return StaffPicker.pick(booked, inUse, eligible, start, end, buffer, zone, true)
                .or(() -> StaffPicker.pick(booked, inUse, eligible, start, end, buffer, zone, false));
    }
}
