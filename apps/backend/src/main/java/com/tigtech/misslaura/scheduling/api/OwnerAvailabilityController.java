package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.RulesResolver;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.SchedulingMode;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.application.SlotQuery;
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

    static final int MAX_DAYS = 62;

    private final AvailabilityService availability;
    private final BusinessSettingsService settings;
    private final ClientGroupService groups;
    private final CatalogService catalog;
    private final RulesResolver rules;

    public OwnerAvailabilityController(AvailabilityService availability, BusinessSettingsService settings,
                                       ClientGroupService groups, CatalogService catalog, RulesResolver rules) {
        this.availability = availability;
        this.settings = settings;
        this.groups = groups;
        this.catalog = catalog;
        this.rules = rules;
    }

    @GetMapping
    @Operation(summary = "Suggested start times of a group, ignoring the minimum notice",
            description = "The times the group would offer: fixed slots for a fixed-slot service, otherwise the grid inside its open windows. "
                    + "The owner may still book any other time. Give serviceId, or durationMinutes for a booking with no service; "
                    + "pass excludeAppointmentId when moving one. At most 62 days per call.")
    public AvailabilityResponse availability(
            @RequestParam UUID groupId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) Integer durationMinutes,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID excludeAppointmentId,
            @RequestParam(required = false) UUID staffId) {
        if (to.isBefore(from)) {
            throw ApplicationException.badRequest("\"to\" must not be before \"from\".");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw ApplicationException.badRequest("Ask for at most " + MAX_DAYS + " days at a time.");
        }
        ClientGroupView group = groups.get(groupId);
        EffectiveBookingRules effective = rules.forLink(group, null, null);
        SchedulingMode mode = SchedulingMode.FIXED_SLOTS;
        int duration = effective.timeOnlyDurationMinutes();
        if (serviceId != null) {
            ServiceView service = catalog.get(serviceId);
            mode = service.schedulingMode();
            duration = service.durationMinutes();
        }
        if (durationMinutes != null) {
            duration = durationMinutes;
        }
        if (duration < 1 || duration > 24 * 60) {
            throw ApplicationException.badRequest("Duration must be between 1 minute and 24 hours.");
        }
        Map<LocalDate, List<Slot>> slots = availability.freeSlots(
                new SlotQuery(group.calendarId(), group.id(), null, mode, duration, effective, true, excludeAppointmentId, serviceId, staffId), from, to);
        Map<LocalDate, List<Instant>> days = new LinkedHashMap<>();
        slots.forEach((date, list) -> days.put(date, list.stream().map(Slot::start).toList()));
        return new AvailabilityResponse(null, settings.get().timeZone(), duration, days);
    }
}
