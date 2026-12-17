package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.domain.Slot;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/availability")
@Tag(name = "Owner: availability")
public class OwnerAvailabilityController {

    private final AvailabilityService availability;
    private final BusinessSettingsService settings;

    public OwnerAvailabilityController(AvailabilityService availability, BusinessSettingsService settings) {
        this.availability = availability;
        this.settings = settings;
    }

    @GetMapping
    @Operation(summary = "Free start times for a length of time, ignoring the minimum notice",
            description = "Used when the owner books or moves an appointment. Pass excludeAppointmentId when moving one, "
                    + "so it does not block its own new time. staffId defaults to the first active staff member. At most 62 days per call.")
    public AvailabilityResponse availability(
            @RequestParam int durationMinutes,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID excludeAppointmentId,
            @RequestParam(required = false) UUID staffId) {
        if (durationMinutes < 1 || durationMinutes > 24 * 60) {
            throw ApplicationException.badRequest("Duration must be between 1 minute and 24 hours.");
        }
        if (to.isBefore(from)) {
            throw ApplicationException.badRequest("\"to\" must not be before \"from\".");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > PublicAvailabilityController.MAX_DAYS) {
            throw ApplicationException.badRequest("Ask for at most " + PublicAvailabilityController.MAX_DAYS + " days at a time.");
        }
        Map<LocalDate, List<Slot>> slots = availability.freeSlots(staffId, durationMinutes, from, to, true, excludeAppointmentId);
        Map<LocalDate, List<Instant>> days = new LinkedHashMap<>();
        slots.forEach((date, list) -> days.put(date, list.stream().map(Slot::start).toList()));
        return new AvailabilityResponse(null, settings.get().timeZone(), durationMinutes, days);
    }
}
