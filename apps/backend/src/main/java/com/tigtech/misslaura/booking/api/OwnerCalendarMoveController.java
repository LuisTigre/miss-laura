package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.CalendarMoveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/groups")
@Tag(name = "Owner: groups")
public class OwnerCalendarMoveController {

    private final CalendarMoveService moves;

    public OwnerCalendarMoveController(CalendarMoveService moves) {
        this.moves = moves;
    }

    public record OverlapResponse(OwnerAppointmentResponse moving, OwnerAppointmentResponse existing) {
    }

    public record MoveCheckResponse(int upcomingCount, List<OverlapResponse> overlaps) {
    }

    @GetMapping("/{id}/calendar-move-check")
    @Operation(summary = "What moving a group to another calendar would do",
            description = "Lists the group's upcoming appointments that would overlap appointments already on the target calendar. "
                    + "Saving the move is refused (409) while any exist; with none, the upcoming appointments move along.")
    public MoveCheckResponse check(@PathVariable UUID id, @RequestParam UUID calendarId) {
        CalendarMoveService.MoveCheck check = moves.check(id, calendarId);
        return new MoveCheckResponse(check.upcomingCount(), check.overlaps().stream()
                .map(o -> new OverlapResponse(OwnerAppointmentResponse.from(o.moving()), OwnerAppointmentResponse.from(o.existing())))
                .toList());
    }
}
