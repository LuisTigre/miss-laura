package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.application.SlotService;
import com.tigtech.misslaura.scheduling.domain.DefaultSlot;
import com.tigtech.misslaura.scheduling.domain.SlotEdit;
import com.tigtech.misslaura.scheduling.domain.SlotOverrideView;
import com.tigtech.misslaura.scheduling.domain.SlotRuleEdit;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

/** Fixed slots, open windows and date overrides: when each client group can be booked. */
@RestController
@RequestMapping("/api/owner")
@Tag(name = "Owner: availability")
public class OwnerSlotController {

    private final SlotService slots;

    public OwnerSlotController(SlotService slots) {
        this.slots = slots;
    }

    public record SlotBody(
            @Schema(description = "The slot's id; send it back to change a slot in place, leave it out for a new one") UUID id,
            @Schema(description = "1 = Monday ... 7 = Sunday") @Min(1) @Max(7) int dayOfWeek,
            @Schema(example = "10:00") @NotBlank String startTime,
            @Schema(description = "A booking on this slot holds the whole range", example = "16:00") @NotBlank String endTime
    ) {
    }

    public record SlotsRequest(@NotNull List<@Valid SlotBody> slots) {
    }

    public record SlotsResponse(List<SlotBody> slots) {
    }

    public record SlotRuleBody(
            @NotNull UUID slotId,
            @Schema(description = "False: the group does not offer this Default slot") boolean enabled,
            @Schema(description = "A later start inside the Default slot; null keeps the Default start", example = "10:00") String startTime,
            @Schema(description = "An earlier end inside the Default slot; null keeps the Default end", example = "14:00") String endTime
    ) {
    }

    public record SlotRulesRequest(@NotNull List<@Valid SlotRuleBody> slots) {
    }

    public record DefaultSlotBody(UUID slotId, int dayOfWeek, String defaultStartTime, String defaultEndTime, boolean enabled,
                                  String startTime, String endTime) {
    }

    public record SlotRulesResponse(List<DefaultSlotBody> slots) {
    }

    public record WindowBody(
            @Schema(description = "1 = Monday ... 7 = Sunday") @Min(1) @Max(7) int dayOfWeek,
            @Schema(example = "09:00") @NotBlank String startTime,
            @Schema(example = "18:00") @NotBlank String endTime
    ) {
    }

    public record WindowsRequest(@NotNull List<@Valid WindowBody> windows) {
    }

    public record WindowsResponse(List<WindowBody> windows) {
    }

    public record OverrideRequest(
            @NotNull LocalDate date,
            @Schema(description = "Null applies to every group") UUID groupId,
            boolean closed,
            @Schema(description = "When not closed, these replace that day's fixed slots", example = "[\"10:00\", \"15:00\"]")
            List<String> startTimes
    ) {
    }

    public record OverrideResponse(UUID id, LocalDate date, UUID groupId, boolean closed, List<String> startTimes) {

        static OverrideResponse from(SlotOverrideView v) {
            return new OverrideResponse(v.id(), v.date(), v.groupId(), v.closed(), v.startTimes().stream().map(LocalTime::toString).toList());
        }
    }

    @GetMapping("/groups/{groupId}/slots")
    @Operation(summary = "The fixed time slots a group offers, per weekday",
            description = "The Default group's own slots, or another group's Default slots as its restrictions leave them. "
                    + "Start and end are wall-clock times in the business time zone; the id is the Default slot's.")
    public SlotsResponse slots(@PathVariable UUID groupId) {
        return respondSlots(slots.slotsWithIds(groupId));
    }

    @PutMapping("/groups/{groupId}/slots")
    @Operation(summary = "Save the Default group's time slots",
            description = "Slots on the same day must not overlap. A slot sent with its id is changed in place and keeps the groups' "
                    + "restrictions on it; a slot left out is removed. Other groups follow these slots and cannot set their own.")
    public SlotsResponse replaceSlots(@PathVariable UUID groupId, @Valid @RequestBody SlotsRequest request) {
        List<SlotEdit> edits = request.slots().stream().map(s -> new SlotEdit(s.id(), range(s.dayOfWeek(), s.startTime(), s.endTime(),
                "Each time slot must end after it starts."))).toList();
        return respondSlots(slots.replaceFixedSlots(groupId, edits));
    }

    @GetMapping("/groups/{groupId}/slot-rules")
    @Operation(summary = "Every Default slot, with what this group offers of it")
    public SlotRulesResponse slotRules(@PathVariable UUID groupId) {
        return respondRules(slots.defaultSlots(groupId));
    }

    @PutMapping("/groups/{groupId}/slot-rules")
    @Operation(summary = "Save a group's restrictions on the Default slots",
            description = "Turn a Default slot off, or keep a shorter range inside it. A slot not sent stays whole.")
    public SlotRulesResponse replaceSlotRules(@PathVariable UUID groupId, @Valid @RequestBody SlotRulesRequest request) {
        List<SlotRuleEdit> edits = request.slots().stream().map(r -> new SlotRuleEdit(r.slotId(), r.enabled(),
                r.startTime() == null || r.startTime().isBlank() ? null : time(r.startTime()),
                r.endTime() == null || r.endTime().isBlank() ? null : time(r.endTime()))).toList();
        return respondRules(slots.replaceSlotRules(groupId, edits));
    }

    @GetMapping("/groups/{groupId}/open-windows")
    @Operation(summary = "The open windows of a group, in which flexible services may be placed")
    public WindowsResponse windows(@PathVariable UUID groupId) {
        return respondWindows(slots.openWindows(groupId));
    }

    @PutMapping("/groups/{groupId}/open-windows")
    @Operation(summary = "Replace the open windows of a group",
            description = "Several windows per day are allowed; they must not overlap. A group with none offers no flexible times.")
    public WindowsResponse replaceWindows(@PathVariable UUID groupId, @Valid @RequestBody WindowsRequest request) {
        List<WeeklyRange> ranges = request.windows().stream().map(w -> range(w.dayOfWeek(), w.startTime(), w.endTime(),
                "Closing time must be after opening time.")).toList();
        return respondWindows(slots.replaceOpenWindows(groupId, ranges));
    }

    @GetMapping("/slot-overrides")
    @Operation(summary = "Date overrides in a range", description = "With groupId: that group's own and the all-groups ones. Without: all of them.")
    public List<OverrideResponse> overrides(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                            @RequestParam(required = false) UUID groupId) {
        if (to.isBefore(from)) {
            throw ApplicationException.badRequest("\"to\" must not be before \"from\".");
        }
        return slots.listOverrides(from, to, groupId).stream().map(OverrideResponse::from).toList();
    }

    @PutMapping("/slot-overrides")
    @Operation(summary = "Close a day or change its times, for one group or for all groups",
            description = "One override per date and group; sending it again replaces it. A closed date also closes that day's open windows.")
    public OverrideResponse upsertOverride(@Valid @RequestBody OverrideRequest request) {
        List<LocalTime> times = request.startTimes() == null ? List.of() : request.startTimes().stream().map(OwnerSlotController::time).toList();
        return OverrideResponse.from(slots.upsertOverride(request.date(), request.groupId(), request.closed(), times));
    }

    @DeleteMapping("/slot-overrides/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a date override")
    public void deleteOverride(@PathVariable UUID id) {
        slots.deleteOverride(id);
    }

    private static SlotsResponse respondSlots(List<SlotEdit> slots) {
        return new SlotsResponse(slots.stream().map(s -> new SlotBody(s.id(), s.range().day().getValue(), s.range().start().toString(),
                s.range().end().toString())).toList());
    }

    private static SlotRulesResponse respondRules(List<DefaultSlot> slots) {
        return new SlotRulesResponse(slots.stream().map(s -> new DefaultSlotBody(s.slotId(), s.base().day().getValue(),
                s.base().start().toString(), s.base().end().toString(), s.enabled(), s.start().toString(), s.end().toString())).toList());
    }

    private static WeeklyRange range(int dayOfWeek, String startTime, String endTime, String endBeforeStart) {
        LocalTime start = time(startTime);
        LocalTime end = time(endTime);
        if (!end.isAfter(start)) {
            throw ApplicationException.badRequest(endBeforeStart);
        }
        return new WeeklyRange(DayOfWeek.of(dayOfWeek), start, end);
    }

    private static WindowsResponse respondWindows(List<WeeklyRange> ranges) {
        return new WindowsResponse(ranges.stream().map(r -> new WindowBody(r.day().getValue(), r.start().toString(), r.end().toString())).toList());
    }

    private static LocalTime time(String value) {
        try {
            return LocalTime.parse(value);
        } catch (DateTimeParseException e) {
            throw ApplicationException.badRequest("Times must look like 09:00.");
        }
    }
}
