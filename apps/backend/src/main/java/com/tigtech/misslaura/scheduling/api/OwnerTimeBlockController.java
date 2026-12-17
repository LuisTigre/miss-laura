package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.application.TimeBlockService;
import com.tigtech.misslaura.scheduling.domain.TimeBlockView;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/time-blocks")
@Tag(name = "Owner: availability")
public class OwnerTimeBlockController {

    private final TimeBlockService blocks;

    public OwnerTimeBlockController(TimeBlockService blocks) {
        this.blocks = blocks;
    }

    public record TimeBlockRequest(@NotNull Instant startAt, @NotNull Instant endAt, @Size(max = 200) String reason,
                                   UUID calendarId) {
    }

    public record TimeBlockResponse(UUID id, Instant startAt, Instant endAt, String reason, UUID calendarId) {

        static TimeBlockResponse from(TimeBlockView v) {
            return new TimeBlockResponse(v.id(), v.startAt(), v.endAt(), v.reason(), v.calendarId());
        }
    }

    @GetMapping
    @Operation(summary = "Blocked times that overlap a range", description = "from and to are ISO-8601 instants.")
    public List<TimeBlockResponse> list(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        if (!to.isAfter(from)) {
            throw ApplicationException.badRequest("\"to\" must be after \"from\".");
        }
        return blocks.overlapping(from, to).stream().map(TimeBlockResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add time off: a day off, a holiday or a few hours",
            description = "Without calendarId the whole business is closed; with one, only that calendar is off.")
    public TimeBlockResponse create(@Valid @RequestBody TimeBlockRequest request) {
        return TimeBlockResponse.from(blocks.create(request.startAt(), request.endAt(), request.reason(), request.calendarId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a blocked time")
    public void delete(@PathVariable UUID id) {
        blocks.delete(id);
    }
}
