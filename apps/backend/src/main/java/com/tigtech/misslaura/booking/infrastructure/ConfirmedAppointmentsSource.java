package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.scheduling.domain.BookedTimeSource;
import com.tigtech.misslaura.scheduling.domain.BookedTime;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Lets the availability engine (scheduling) see the appointments of one calendar, including ones holding a slot for a deposit without depending on this module. */
@Component
class ConfirmedAppointmentsSource implements BookedTimeSource {

    private final AppointmentRepository appointments;

    ConfirmedAppointmentsSource(AppointmentRepository appointments) {
        this.appointments = appointments;
    }

    @Override
    public List<BookedTime> holdingBetween(UUID calendarId, Instant from, Instant to, UUID excludedAppointmentId) {
        List<AppointmentEntity> found = excludedAppointmentId == null
                ? appointments.findOverlappingOnCalendar(calendarId, from, to, AppointmentStatus.HOLDING_SLOT)
                : appointments.findOverlappingOnCalendarExcluding(calendarId, from, to, AppointmentStatus.HOLDING_SLOT, excludedAppointmentId);
        return found.stream().map(a -> new BookedTime(a.getStartAt(), a.getEndAt(), a.getStaffId())).toList();
    }
}
