package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.domain.Slot;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public/availability")
@Tag(name = "Public booking")
@SecurityRequirements
public class PublicAvailabilityController {

    static final int MAX_DAYS = 62;

    private final CatalogService catalog;
    private final AvailabilityService availability;
    private final BusinessSettingsService settings;

    public PublicAvailabilityController(CatalogService catalog, AvailabilityService availability, BusinessSettingsService settings) {
        this.catalog = catalog;
        this.availability = availability;
        this.settings = settings;
    }

    @GetMapping
    @Operation(summary = "Free start times per day for a service",
            description = "Dates are in the business time zone. At most 62 days per call.")
    public AvailabilityResponse availability(
            @RequestParam("service") String serviceSlug,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (to.isBefore(from)) {
            throw ApplicationException.badRequest("\"to\" must not be before \"from\".");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw ApplicationException.badRequest("Ask for at most " + MAX_DAYS + " days at a time.");
        }
        ServiceView service = catalog.findActiveBySlug(serviceSlug)
                .orElseThrow(() -> ApplicationException.notFound("This service is not available."));

        Map<LocalDate, List<Slot>> slots = availability.freeSlots(service.durationMinutes(), from, to);
        Map<LocalDate, List<java.time.Instant>> days = new LinkedHashMap<>();
        slots.forEach((date, list) -> days.put(date, list.stream().map(Slot::start).toList()));
        return new AvailabilityResponse(service.slug(), settings.get().timeZone(), service.durationMinutes(), days);
    }
}
