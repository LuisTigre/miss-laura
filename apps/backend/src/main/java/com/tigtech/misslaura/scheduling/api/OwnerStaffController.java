package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.scheduling.domain.StaffView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/staff")
@Tag(name = "Owner: availability")
public class OwnerStaffController {

    private final StaffService staff;

    public OwnerStaffController(StaffService staff) {
        this.staff = staff;
    }

    public record StaffResponse(UUID id, String name, boolean active) {

        static StaffResponse from(StaffView v) {
            return new StaffResponse(v.id(), v.name(), v.active());
        }
    }

    @GetMapping
    @Operation(summary = "Staff members whose weekly hours and exceptions can be edited")
    public List<StaffResponse> list() {
        staff.defaultStaffId();
        return staff.list().stream().map(StaffResponse::from).toList();
    }
}
