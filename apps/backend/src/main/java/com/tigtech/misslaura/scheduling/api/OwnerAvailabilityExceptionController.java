package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.application.AvailabilityExceptionService;
import com.tigtech.misslaura.scheduling.domain.AvailabilityException;
import com.tigtech.misslaura.scheduling.domain.ExceptionKind;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/availability-exceptions")
@Tag(name = "Owner: availability")
public class OwnerAvailabilityExceptionController {

    private static final int MAX_RANGE_DAYS = 800;

    private final AvailabilityExceptionService exceptions;

    public OwnerAvailabilityExceptionController(AvailabilityExceptionService exceptions) {
        this.exceptions = exceptions;
    }

    public record ExceptionRequest(
            @NotNull LocalDate date,
            @NotNull ExceptionKind kind,
            @Schema(description = "Required for CUSTOM_HOURS and EXTRA_SHIFT, empty for DAY_OFF", example = "10:00") String startTime,
            @Schema(description = "Required for CUSTOM_HOURS and EXTRA_SHIFT, empty for DAY_OFF", example = "14:00") String endTime,
            @Size(max = 200) String reason
    ) {
    }

    public record ExceptionResponse(UUID id, UUID staffId, LocalDate date, ExceptionKind kind, String startTime, String endTime, String reason) {

        static ExceptionResponse from(AvailabilityException e) {
            return new ExceptionResponse(e.id(), e.staffId(), e.date(), e.kind(),
                    e.start() == null ? null : e.start().toString(), e.end() == null ? null : e.end().toString(), e.reason());
        }
    }

    @GetMapping
    @Operation(summary = "Date-specific exceptions in a range of dates",
            description = "from and to are dates (YYYY-MM-DD), both included.")
    public List<ExceptionResponse> list(@RequestParam(required = false) UUID staffId,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (to.isBefore(from) || from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw ApplicationException.badRequest("\"to\" must not be before \"from\", and at most " + MAX_RANGE_DAYS + " days apart.");
        }
        return exceptions.between(staffId, from, to).stream().map(ExceptionResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an exception to the weekly schedule",
            description = "DAY_OFF closes the date. CUSTOM_HOURS replaces that date's weekly hours (add several for several ranges). "
                    + "EXTRA_SHIFT adds a range on top of the weekly hours, also on a normally closed day.")
    public ExceptionResponse create(@RequestParam(required = false) UUID staffId, @Valid @RequestBody ExceptionRequest request) {
        LocalTime start = parse(request.startTime());
        LocalTime end = parse(request.endTime());
        return ExceptionResponse.from(exceptions.create(staffId, request.date(), request.kind(), start, end, request.reason()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove an exception; the weekly schedule applies to that date again")
    public void delete(@PathVariable UUID id) {
        exceptions.delete(id);
    }

    private static LocalTime parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(value);
        } catch (DateTimeParseException e) {
            throw ApplicationException.badRequest("Times must look like 09:00.");
        }
    }
}
