package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.scheduling.domain.StaffView;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Puts an appointment on a staff member (or on nobody), keeping their name for the record. */
@Component
class StaffAssignment {

    private final StaffService staff;

    StaffAssignment(StaffService staff) {
        this.staff = staff;
    }

    void assign(AppointmentEntity appointment, UUID staffId) {
        appointment.setStaffId(staffId);
        appointment.setStaffName(staffId == null ? null : staff.find(staffId).map(StaffView::name).orElse(null));
    }
}
