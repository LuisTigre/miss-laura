package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.application.WeeklyHoursService;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/weekly-hours")
@Tag(name = "Owner: availability")
public class OwnerWeeklyHoursController {

    private final WeeklyHoursService weeklyHours;

    public OwnerWeeklyHoursController(WeeklyHoursService weeklyHours) {
        this.weeklyHours = weeklyHours;
    }

    public record HoursRange(
            @Schema(description = "1 = Monday ... 7 = Sunday") @Min(1) @Max(7) int dayOfWeek,
            @Schema(example = "09:00") @NotBlank String startTime,
            @Schema(example = "13:00") @NotBlank String endTime
    ) {
    }

    public record WeeklyHoursRequest(@NotNull List<@Valid HoursRange> ranges) {
    }

    public record WeeklyHoursResponse(List<HoursRange> ranges) {
    }

    @GetMapping
    @Operation(summary = "The fixed weekly base schedule",
            description = "Wall-clock times in the business time zone. Date-specific changes are availability exceptions. "
                    + "staffId defaults to the studio's first active staff member.")
    public WeeklyHoursResponse get(@RequestParam(required = false) UUID staffId) {
        return respond(weeklyHours.week(staffId));
    }

    @PutMapping
    @Operation(summary = "Replace the whole weekly base schedule",
            description = "Several ranges per day are allowed (for example 09:00-13:00 and 14:00-18:00); they must not overlap.")
    public WeeklyHoursResponse replace(@RequestParam(required = false) UUID staffId,
                                       @Valid @RequestBody WeeklyHoursRequest request) {
        List<WeeklyRange> ranges = request.ranges().stream().map(OwnerWeeklyHoursController::toRange).toList();
        return respond(weeklyHours.replaceWeek(staffId, ranges));
    }

    private static WeeklyHoursResponse respond(List<WeeklyRange> ranges) {
        return new WeeklyHoursResponse(ranges.stream()
                .map(r -> new HoursRange(r.day().getValue(), r.start().toString(), r.end().toString()))
                .toList());
    }

    private static WeeklyRange toRange(HoursRange range) {
        try {
            LocalTime start = LocalTime.parse(range.startTime());
            LocalTime end = LocalTime.parse(range.endTime());
            if (!end.isAfter(start)) {
                throw ApplicationException.badRequest("Closing time must be after opening time.");
            }
            return new WeeklyRange(DayOfWeek.of(range.dayOfWeek()), start, end);
        } catch (DateTimeParseException e) {
            throw ApplicationException.badRequest("Times must look like 09:00.");
        }
    }
}
