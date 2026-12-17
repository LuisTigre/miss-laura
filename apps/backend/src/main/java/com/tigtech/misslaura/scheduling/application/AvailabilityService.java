package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.scheduling.domain.AvailabilityEngine;
import com.tigtech.misslaura.scheduling.domain.AvailabilityRequest;
import com.tigtech.misslaura.scheduling.domain.AvailabilityRules;
import com.tigtech.misslaura.scheduling.domain.BookedTimeSource;
import com.tigtech.misslaura.scheduling.domain.BusinessSettings;
import com.tigtech.misslaura.scheduling.domain.Slot;
import com.tigtech.misslaura.scheduling.domain.TimeRange;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Loads the data the availability engine needs and runs it. */
@Service
public class AvailabilityService {

    /** Appointments and blocks reach past the asked dates, so the lookup window is a day wider on each side, plus the buffer. */
    private static final Duration BASE_LOOKUP_MARGIN = Duration.ofDays(1);

    private final BusinessSettingsService settingsService;
    private final StaffService staff;
    private final WeeklyHoursService weeklyHours;
    private final AvailabilityExceptionService exceptions;
    private final TimeBlockService timeBlocks;
    private final List<BookedTimeSource> bookedTimeSources;
    private final Clock clock;

    public AvailabilityService(BusinessSettingsService settingsService, StaffService staff, WeeklyHoursService weeklyHours,
                               AvailabilityExceptionService exceptions, TimeBlockService timeBlocks,
                               List<BookedTimeSource> bookedTimeSources, Clock clock) {
        this.settingsService = settingsService;
        this.staff = staff;
        this.weeklyHours = weeklyHours;
        this.exceptions = exceptions;
        this.timeBlocks = timeBlocks;
        this.bookedTimeSources = bookedTimeSources;
        this.clock = clock;
    }

    @Transactional
    public Map<LocalDate, List<Slot>> freeSlots(int durationMinutes, LocalDate from, LocalDate to) {
        return freeSlots(durationMinutes, from, to, false, null);
    }

    /**
     * @param ignoreMinNotice  true when the owner books or moves an appointment herself
     * @param excludedAppointmentId an appointment that is being moved and must not block its own new time
     */
    @Transactional
    public Map<LocalDate, List<Slot>> freeSlots(int durationMinutes, LocalDate from, LocalDate to,
                                                boolean ignoreMinNotice, UUID excludedAppointmentId) {
        return freeSlots(null, durationMinutes, from, to, ignoreMinNotice, excludedAppointmentId);
    }

    /**
     * Slots are generated on the fly from the staff member's weekly base schedule, adjusted by the exceptions
     * of the asked dates, minus blocked times and booked appointments. {@code staffId} null means the default one.
     */
    @Transactional
    public Map<LocalDate, List<Slot>> freeSlots(UUID staffId, int durationMinutes, LocalDate from, LocalDate to,
                                                boolean ignoreMinNotice, UUID excludedAppointmentId) {
        UUID staffMember = staff.resolve(staffId);
        BusinessSettings settings = settingsService.get();
        ZoneId zone = settings.zone();
        AvailabilityRules rules = ignoreMinNotice ? settings.availabilityRules().withoutMinNotice() : settings.availabilityRules();

        Duration margin = BASE_LOOKUP_MARGIN.plusMinutes(settings.bufferMinutes());
        Instant windowStart = from.atStartOfDay(zone).toInstant().minus(margin);
        Instant windowEnd = to.plusDays(1).atStartOfDay(zone).toInstant().plus(margin);

        List<TimeRange> blocks = timeBlocks.overlapping(windowStart, windowEnd).stream()
                .map(b -> new TimeRange(b.startAt(), b.endAt()))
                .toList();
        List<TimeRange> booked = new ArrayList<>();
        for (BookedTimeSource source : bookedTimeSources) {
            booked.addAll(source.confirmedBetween(staffMember, windowStart, windowEnd, excludedAppointmentId));
        }

        return AvailabilityEngine.freeSlots(new AvailabilityRequest(
                from, to, durationMinutes, weeklyHours.week(staffMember), exceptions.between(staffMember, from, to),
                blocks, booked, rules, clock.instant()));
    }

    /** The pause kept after every appointment. */
    @Transactional(readOnly = true)
    public Duration buffer() {
        return Duration.ofMinutes(settingsService.get().bufferMinutes());
    }

    /** True when a service of this length can start exactly at {@code start}. */
    @Transactional
    public boolean isSlotFree(int durationMinutes, Instant start, boolean ignoreMinNotice, UUID excludedAppointmentId) {
        return isSlotFree(null, durationMinutes, start, ignoreMinNotice, excludedAppointmentId);
    }

    /** True when a service of this length can start exactly at {@code start} for {@code staffId} (null: the default staff member). */
    @Transactional
    public boolean isSlotFree(UUID staffId, int durationMinutes, Instant start, boolean ignoreMinNotice, UUID excludedAppointmentId) {
        ZoneId zone = settingsService.get().zone();
        LocalDate day = start.atZone(zone).toLocalDate();
        return freeSlots(staffId, durationMinutes, day, day, ignoreMinNotice, excludedAppointmentId)
                .getOrDefault(day, List.of()).stream()
                .anyMatch(slot -> slot.start().equals(start));
    }
}
