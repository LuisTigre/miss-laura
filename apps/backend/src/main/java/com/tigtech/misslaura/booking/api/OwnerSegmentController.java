package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.ClientDirectoryService;
import com.tigtech.misslaura.booking.application.SegmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/segments")
@Tag(name = "Owner: segments")
public class OwnerSegmentController {

    private final SegmentService segments;
    private final ClientDirectoryService directory;

    public OwnerSegmentController(SegmentService segments, ClientDirectoryService directory) {
        this.segments = segments;
        this.directory = directory;
    }

    public record SegmentRequest(@NotBlank @Size(max = 120) String name, SegmentFilterBody filter) {
    }

    public record SegmentResponse(UUID id, String name, SegmentFilterBody filter, int count, int campaignCount) {

        static SegmentResponse from(SegmentService.Segment s) {
            return new SegmentResponse(s.id(), s.name(), SegmentFilterBody.of(s.filter()), s.count(), s.campaignCount());
        }
    }

    public record CountsResponse(int count, int campaignCount) {
    }

    @GetMapping
    @Operation(summary = "Saved segments with how many clients match each today",
            description = "count is everyone who matches; campaignCount only those who agreed to hear from the owner.")
    public List<SegmentResponse> list() {
        return segments.list().stream().map(SegmentResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Save the current filters as a segment")
    public SegmentResponse create(@Valid @RequestBody SegmentRequest request) {
        return SegmentResponse.from(segments.create(request.name(), filterOf(request)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename a segment or change its filters")
    public SegmentResponse update(@PathVariable UUID id, @Valid @RequestBody SegmentRequest request) {
        return SegmentResponse.from(segments.update(id, request.name(), filterOf(request)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a segment (never its clients)")
    public void delete(@PathVariable UUID id) {
        segments.delete(id);
    }

    @PostMapping("/preview")
    @Operation(summary = "How many clients match these filters today, without saving them")
    public CountsResponse preview(@RequestBody SegmentFilterBody filter) {
        var counts = segments.preview(filter.toFilter());
        return new CountsResponse(counts.count(), counts.campaignCount());
    }

    @GetMapping("/{id}/clients")
    @Operation(summary = "The clients in a segment, with her group, services done and last visit")
    public List<ClientRowResponse> clients(@PathVariable UUID id) {
        return directory.find(segments.get(id).filter(), null).stream().map(ClientRowResponse::from).toList();
    }

    @GetMapping("/{id}/export.csv")
    @Operation(summary = "Download a segment as CSV: name, phone, email, Instagram, group, services, last visit",
            description = "purpose=CAMPAIGN (default) contains only clients who agreed to hear from the owner. "
                    + "purpose=RECORDS contains everyone in the segment and the file name says it is not for marketing.")
    public ResponseEntity<byte[]> export(@PathVariable UUID id,
                                         @RequestParam(defaultValue = "CAMPAIGN") ClientDirectoryService.ExportPurpose purpose) {
        SegmentService.Segment segment = segments.get(id);
        return CsvResponses.of(directory.export(segment.filter(), purpose, null, segment.name()));
    }

    private static com.tigtech.misslaura.booking.domain.SegmentFilter filterOf(SegmentRequest request) {
        return (request.filter() == null ? new SegmentFilterBody(null, null, null, null, null, null, null, null, null) : request.filter()).toFilter();
    }
}
