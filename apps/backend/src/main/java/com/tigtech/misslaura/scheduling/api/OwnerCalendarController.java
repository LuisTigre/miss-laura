package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.scheduling.application.CalendarService;
import com.tigtech.misslaura.scheduling.domain.CalendarView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/calendars")
@Tag(name = "Owner: calendars")
public class OwnerCalendarController {

    private final CalendarService calendars;
    private final ClientGroupService groups;

    public OwnerCalendarController(CalendarService calendars, ClientGroupService groups) {
        this.calendars = calendars;
        this.groups = groups;
    }

    public record CalendarRequest(@NotBlank @Size(max = 120) String name, @Size(max = 7) String color, Boolean active) {
    }

    public record ServedGroup(UUID id, String name, String color) {
    }

    public record CalendarResponse(UUID id, String name, String color, boolean active, int sortOrder, List<ServedGroup> groups) {
    }

    private CalendarResponse respond(CalendarView c) {
        List<ServedGroup> served = groups.onCalendar(c.id()).stream().map(OwnerCalendarController::served).toList();
        return new CalendarResponse(c.id(), c.name(), c.color(), c.active(), c.sortOrder(), served);
    }

    private static ServedGroup served(ClientGroupView g) {
        return new ServedGroup(g.id(), g.name(), g.color());
    }

    @GetMapping
    @Operation(summary = "Calendars, each with the groups it serves",
            description = "Groups on the same calendar share one agenda: a booking in one blocks the others.")
    public List<CalendarResponse> list() {
        return calendars.list().stream().map(this::respond).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a calendar (a person or team)")
    public CalendarResponse create(@Valid @RequestBody CalendarRequest request) {
        return respond(calendars.create(request.name(), request.color()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename a calendar, change its color, or archive it",
            description = "A calendar that still serves active groups cannot be archived (409).")
    public CalendarResponse update(@PathVariable UUID id, @Valid @RequestBody CalendarRequest request) {
        return respond(calendars.update(id, request.name(), request.color(), request.active() == null || request.active()));
    }
}
