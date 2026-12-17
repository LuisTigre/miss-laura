package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.ReviewService;
import com.tigtech.misslaura.booking.domain.ReviewView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/reviews")
@Tag(name = "Owner: reviews")
public class OwnerReviewController {

    private final ReviewService reviews;

    public OwnerReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    public record OwnerReview(UUID id, UUID appointmentId, int rating, String comment, String authorName, String clientName, String serviceName,
                              Instant appointmentStartAt, Instant createdAt, boolean hidden, String ownerReply, Instant ownerRepliedAt) {

        static OwnerReview from(ReviewView r) {
            return new OwnerReview(r.id(), r.appointmentId(), r.rating(), r.comment(), r.authorName(), r.clientName(), r.serviceName(),
                    r.appointmentStartAt(), r.createdAt(), r.hidden(), r.ownerReply(), r.ownerRepliedAt());
        }
    }

    public record ReviewList(double average, int visibleCount, int hiddenCount, List<OwnerReview> reviews) {
    }

    public record VisibilityRequest(boolean hidden) {
    }

    public record ReplyRequest(@Size(max = 1000) String reply) {
    }

    @GetMapping
    @Operation(summary = "Every review, hidden ones included, with the public average")
    public ReviewList list() {
        var summary = reviews.summary();
        List<OwnerReview> all = reviews.ownerList().stream().map(OwnerReview::from).toList();
        return new ReviewList(summary.average(), summary.count(), all.size() - summary.count(), all);
    }

    @PutMapping("/{id}/visibility")
    @Operation(summary = "Hide a review from the public page, or show it again")
    public OwnerReview visibility(@PathVariable UUID id, @RequestBody VisibilityRequest body) {
        return OwnerReview.from(reviews.setHidden(id, body.hidden()));
    }

    @PutMapping("/{id}/reply")
    @Operation(summary = "Write or change the public reply to a review; an empty reply removes it")
    public OwnerReview reply(@PathVariable UUID id, @Valid @RequestBody ReplyRequest body) {
        return OwnerReview.from(reviews.reply(id, body.reply()));
    }
}
