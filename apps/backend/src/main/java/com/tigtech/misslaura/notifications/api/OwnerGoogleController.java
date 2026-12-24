package com.tigtech.misslaura.notifications.api;

import com.tigtech.misslaura.notifications.application.GoogleConnectionService;
import com.tigtech.misslaura.notifications.infrastructure.GoogleOAuthClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The owner connects, sets up and disconnects their own Google Calendar. */
@RestController
@RequestMapping("/api/owner/integrations/google")
@Tag(name = "Owner: Google Calendar")
public class OwnerGoogleController {

    private final GoogleConnectionService connections;

    public OwnerGoogleController(GoogleConnectionService connections) {
        this.connections = connections;
    }

    public record StatusResponse(boolean available, boolean connected, boolean needsReconnect, String email, String calendarId,
                                 String calendarName, String lastError) {
        static StatusResponse of(GoogleConnectionService.Status s) {
            return new StatusResponse(s.available(), s.connected(), s.needsReconnect(), s.email(), s.calendarId(), s.calendarName(), s.lastError());
        }
    }

    public record StartResponse(String url) {
    }

    public record CalendarResponse(String id, String name, boolean primary) {
    }

    public record CalendarChoice(@NotBlank @Size(max = 300) String calendarId, @Size(max = 300) String calendarName) {
    }

    @GetMapping
    @Operation(summary = "Whether this business's Google Calendar is connected, and to which account and calendar")
    public StatusResponse status() {
        return StatusResponse.of(connections.status());
    }

    @PostMapping("/start")
    @Operation(summary = "The Google page where the owner allows access to their calendar; open it in the browser")
    public StartResponse start() {
        return new StartResponse(connections.startUrl());
    }

    @GetMapping("/calendars")
    @Operation(summary = "The owner's calendars that can take appointments")
    public List<CalendarResponse> calendars() {
        return connections.calendars().stream().map((GoogleOAuthClient.GoogleCalendar c) -> new CalendarResponse(c.id(), c.name(), c.primary())).toList();
    }

    @PutMapping("/calendar")
    @Operation(summary = "Choose which calendar gets the appointments")
    public StatusResponse chooseCalendar(@Valid @RequestBody CalendarChoice body) {
        return StatusResponse.of(connections.chooseCalendar(body.calendarId(), body.calendarName()));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Disconnect: stop writing to the calendar and drop the Google permission")
    public void disconnect() {
        connections.disconnect();
    }
}
