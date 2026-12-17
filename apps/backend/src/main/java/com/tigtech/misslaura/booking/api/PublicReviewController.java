package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.ReviewService;
import com.tigtech.misslaura.booking.domain.ReviewView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/public/reviews")
@Tag(name = "Public reviews")
@SecurityRequirements
public class PublicReviewController {

    private final ReviewService reviews;

    public PublicReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    public record PublicReview(UUID id, int rating, String comment, String authorName, String serviceName, Instant createdAt,
                               String ownerReply, Instant ownerRepliedAt) {

        static PublicReview from(ReviewView r) {
            return new PublicReview(r.id(), r.rating(), r.comment(), r.authorName(), r.serviceName(), r.createdAt(), r.ownerReply(), r.ownerRepliedAt());
        }
    }

    public record ReviewList(double average, int count, List<PublicReview> reviews) {
    }

    public record InvitationResponse(String serviceName, Instant startAt, String clientFirstName, boolean canReview, String notReviewableReason,
                                     PublicReview existing) {
    }

    public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {
    }

    @GetMapping
    @Operation(summary = "Visible reviews, newest first, with the average rating")
    public ReviewList list(@RequestParam(defaultValue = "20") int limit) {
        var summary = reviews.summary();
        return new ReviewList(summary.average(), summary.count(), reviews.publicList(limit).stream().map(PublicReview::from).toList());
    }

    @GetMapping("/{token}")
    @Operation(summary = "The visit behind a review link and whether it can be reviewed")
    public InvitationResponse invitation(@PathVariable String token) {
        var i = reviews.invitation(token);
        return new InvitationResponse(i.serviceName(), i.startAt(), i.clientFirstName(), i.canReview(), i.notReviewableReason(),
                i.existing() == null ? null : PublicReview.from(i.existing()));
    }

    @PostMapping("/{token}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Leave a review for a finished visit")
    public PublicReview submit(@PathVariable String token, @Valid @RequestBody ReviewRequest body) {
        return PublicReview.from(reviews.submit(token, body.rating(), body.comment()));
    }
}
