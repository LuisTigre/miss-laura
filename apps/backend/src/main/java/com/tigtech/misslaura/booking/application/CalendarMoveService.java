package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.events.GroupCalendarChanged;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Moving a group to another calendar: its upcoming appointments move with it, unless they would overlap
 * appointments already on the target calendar. {@link #check} lets the panel list those before saving.
 */
@Service
public class CalendarMoveService {

    private final AppointmentRepository appointments;
    private final Clock clock;

    public CalendarMoveService(AppointmentRepository appointments, Clock clock) {
        this.appointments = appointments;
        this.clock = clock;
    }

    public record Overlap(AppointmentView moving, AppointmentView existing) {
    }

    public record MoveCheck(int upcomingCount, List<Overlap> overlaps) {
    }

    @Transactional(readOnly = true)
    public MoveCheck check(UUID groupId, UUID toCalendarId) {
        List<AppointmentEntity> moving = appointments.findHoldingOfGroupFrom(groupId, clock.instant(), AppointmentStatus.HOLDING_SLOT);
        List<AppointmentEntity> onTarget = appointments.findHoldingOnCalendarFrom(toCalendarId, clock.instant(), AppointmentStatus.HOLDING_SLOT);
        List<Overlap> overlaps = new ArrayList<>();
        for (AppointmentEntity m : moving) {
            if (m.getCalendarId().equals(toCalendarId)) {
                continue;
            }
            for (AppointmentEntity t : onTarget) {
                // Two staff members can work at the same time; the database only refuses the same one twice.
                if (java.util.Objects.equals(t.getStaffId(), m.getStaffId())
                        && t.getStartAt().isBefore(m.getGuardEndAt()) && m.getStartAt().isBefore(t.getGuardEndAt())) {
                    overlaps.add(new Overlap(m.toView(), t.toView()));
                }
            }
        }
        return new MoveCheck(moving.size(), overlaps);
    }

    @EventListener
    @Transactional
    public void onGroupCalendarChanged(GroupCalendarChanged event) {
        MoveCheck check = check(event.groupId(), event.toCalendarId());
        if (!check.overlaps().isEmpty()) {
            throw ApplicationException.conflict("Moving this group would double-book " + check.overlaps().size()
                    + " appointment(s) on the other calendar. Review the overlaps first.");
        }
        List<AppointmentEntity> moving = appointments.findHoldingOfGroupFrom(event.groupId(), clock.instant(), AppointmentStatus.HOLDING_SLOT);
        for (AppointmentEntity appointment : moving) {
            appointment.setCalendarId(event.toCalendarId());
        }
        appointments.saveAllAndFlush(moving);
    }
}
