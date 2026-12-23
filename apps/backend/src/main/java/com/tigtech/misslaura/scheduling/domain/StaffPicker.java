package com.tigtech.misslaura.scheduling.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Who can take a booking at a time. Without staff members the business is one person: any overlapping appointment
 * makes the time taken (the old rule). With staff members, the first one in order who does the service, works then
 * (when {@code withinHours}) and has no overlapping appointment takes it. Appointments without a staff member still
 * take one person each, so they are subtracted from the free ones. Appointments count with their buffer on both sides.
 */
public final class StaffPicker {

    private StaffPicker() {
    }

    /**
     * @param staffInUse true when the business has active staff members
     * @param candidates the staff members who may take it, in order (already narrowed to the service and the flow)
     */
    public static Optional<Placement> pick(List<BookedTime> booked, boolean staffInUse, List<StaffView> candidates, Instant start,
                                           Instant end, Duration buffer, ZoneId zone, boolean withinHours) {
        Instant endWithBuffer = end.plus(buffer);
        int unassigned = 0;
        Set<UUID> busy = new HashSet<>();
        for (BookedTime b : booked) {
            if (b.start().isBefore(endWithBuffer) && start.isBefore(b.end().plus(buffer))) {
                if (b.staffId() == null) {
                    unassigned++;
                } else {
                    busy.add(b.staffId());
                }
            }
        }
        if (!staffInUse) {
            return unassigned == 0 && busy.isEmpty() ? Optional.of(Placement.NO_STAFF) : Optional.empty();
        }
        List<StaffView> free = candidates.stream()
                .filter(s -> !busy.contains(s.id()))
                .filter(s -> !withinHours || works(s, start, end, zone))
                .toList();
        return free.size() > unassigned ? Optional.of(new Placement(free.get(0).id())) : Optional.empty();
    }

    /** True when the visit fits inside one of their weekly ranges; no hours of their own means the business's hours. */
    public static boolean works(StaffView staff, Instant start, Instant end, ZoneId zone) {
        if (staff.hours().isEmpty()) {
            return true;
        }
        ZonedDateTime from = start.atZone(zone);
        ZonedDateTime to = end.atZone(zone);
        LocalDate day = from.toLocalDate();
        LocalTime startTime = from.toLocalTime();
        LocalTime endTime = to.toLocalDate().equals(day) ? to.toLocalTime() : LocalTime.MAX;
        for (WeeklyRange range : staff.hours()) {
            if (range.day() == from.getDayOfWeek() && !startTime.isBefore(range.start()) && !endTime.isAfter(range.end())) {
                return true;
            }
        }
        return false;
    }
}
