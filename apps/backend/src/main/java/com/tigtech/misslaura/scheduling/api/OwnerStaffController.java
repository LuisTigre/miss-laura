package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.StaffChoice;
import com.tigtech.misslaura.catalog.domain.StaffRule;
import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.scheduling.domain.StaffCommand;
import com.tigtech.misslaura.scheduling.domain.StaffView;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The team: staff members with their services and weekly hours, and how each group or link picks one. With no active
 * staff member the business works as one person, as before.
 */
@RestController
@Tag(name = "Owner: team")
public class OwnerStaffController {

    private final StaffService staff;
    private final ClientGroupService groups;
    private final BookingLinkService links;

    public OwnerStaffController(StaffService staff, ClientGroupService groups, BookingLinkService links) {
        this.staff = staff;
        this.groups = groups;
        this.links = links;
    }

    public record HoursBody(@Min(1) @Max(7) int dayOfWeek, @NotNull LocalTime startTime, @NotNull LocalTime endTime) {
    }

    public record StaffRequest(
            String name,
            @Schema(description = "#rrggbb") String color,
            boolean active,
            int sortOrder,
            @Schema(description = "true: they do every service, now and later; serviceIds is ignored") boolean allServices,
            Set<UUID> serviceIds,
            @Schema(description = "Their weekly hours; empty: the business's hours") List<@Valid HoursBody> hours
    ) {
    }

    public record StaffResponse(UUID id, String name, String color, boolean active, int sortOrder, boolean allServices,
                                Set<UUID> serviceIds, List<HoursBody> hours) {

        static StaffResponse from(StaffView v) {
            return new StaffResponse(v.id(), v.name(), v.color(), v.active(), v.sortOrder(), v.allServices(), v.serviceIds(),
                    v.hours().stream().map(h -> new HoursBody(h.day().getValue(), h.start(), h.end())).toList());
        }
    }

    public record StaffRuleBody(
            @Schema(description = "CLIENT_CHOOSES, AUTOMATIC or FIXED. On a link, null follows its group; on a group, null is AUTOMATIC")
            StaffChoice staffChoice,
            @Schema(description = "The staff member of a FIXED flow") UUID staffId
    ) {

        static StaffRuleBody from(StaffRule rule) {
            return new StaffRuleBody(rule.choice(), rule.staffId());
        }
    }

    @GetMapping("/api/owner/staff")
    @Operation(summary = "The team, in order")
    public List<StaffResponse> list() {
        return staff.list().stream().map(StaffResponse::from).toList();
    }

    @PostMapping("/api/owner/staff")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a staff member")
    public StaffResponse create(@Valid @RequestBody StaffRequest request) {
        return StaffResponse.from(staff.create(command(request)));
    }

    @PutMapping("/api/owner/staff/{id}")
    @Operation(summary = "Change a staff member")
    public StaffResponse update(@PathVariable UUID id, @Valid @RequestBody StaffRequest request) {
        return StaffResponse.from(staff.update(id, command(request)));
    }

    @DeleteMapping("/api/owner/staff/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a staff member", description = "Their appointments stay, with their name, and no staff member.")
    public void delete(@PathVariable UUID id) {
        staff.delete(id);
    }

    @GetMapping("/api/owner/groups/{id}/staff-rule")
    @Operation(summary = "How a group picks the staff member")
    public StaffRuleBody groupRule(@PathVariable UUID id) {
        return StaffRuleBody.from(groups.staffRule(id));
    }

    @PutMapping("/api/owner/groups/{id}/staff-rule")
    @Operation(summary = "Set how a group picks the staff member")
    public StaffRuleBody setGroupRule(@PathVariable UUID id, @RequestBody StaffRuleBody body) {
        return StaffRuleBody.from(groups.setStaffRule(id, rule(body)));
    }

    @GetMapping("/api/owner/booking-links/{id}/staff-rule")
    @Operation(summary = "How a link picks the staff member; a null choice follows its group")
    public StaffRuleBody linkRule(@PathVariable UUID id) {
        return StaffRuleBody.from(links.staffRule(id));
    }

    @PutMapping("/api/owner/booking-links/{id}/staff-rule")
    @Operation(summary = "Set how a link picks the staff member; a null choice follows its group")
    public StaffRuleBody setLinkRule(@PathVariable UUID id, @RequestBody StaffRuleBody body) {
        return StaffRuleBody.from(links.setStaffRule(id, rule(body)));
    }

    private StaffRule rule(StaffRuleBody body) {
        if (body.staffChoice() == StaffChoice.FIXED) {
            if (body.staffId() == null || staff.find(body.staffId()).isEmpty()) {
                throw ApplicationException.badRequest("Choose the staff member who takes these bookings.");
            }
        }
        return new StaffRule(body.staffChoice(), body.staffId());
    }

    private static StaffCommand command(StaffRequest r) {
        List<WeeklyRange> hours;
        try {
            hours = r.hours() == null ? List.of() : r.hours().stream()
                    .map(h -> new WeeklyRange(DayOfWeek.of(h.dayOfWeek()), h.startTime(), h.endTime())).toList();
        } catch (IllegalArgumentException e) {
            throw ApplicationException.badRequest("Each working time must end after it starts.");
        }
        return new StaffCommand(r.name(), r.color(), r.active(), r.sortOrder(), r.allServices(), r.serviceIds(), hours);
    }
}
