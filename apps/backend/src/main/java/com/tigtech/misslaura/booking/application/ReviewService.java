package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.ReviewSummary;
import com.tigtech.misslaura.booking.domain.ReviewView;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ReviewEntity;
import com.tigtech.misslaura.booking.infrastructure.ReviewRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Client reviews of finished appointments, and what the owner does with them: hide, show, reply. */
@Service
public class ReviewService {

    static final int MAX_COMMENT = 1000;
    static final int MAX_REPLY = 1000;

    /** What the review page needs to know about the visit behind a link. */
    public record Invitation(String serviceName, java.time.Instant startAt, String clientFirstName, boolean canReview,
                             String notReviewableReason, ReviewView existing) {
    }

    private final ReviewRepository reviews;
    private final AppointmentRepository appointments;
    private final Clock clock;

    public ReviewService(ReviewRepository reviews, AppointmentRepository appointments, Clock clock) {
        this.reviews = reviews;
        this.appointments = appointments;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Invitation invitation(String token) {
        AppointmentEntity appointment = byToken(token);
        Optional<ReviewEntity> existing = reviews.findByAppointmentId(appointment.getId());
        String reason = existing.isPresent() ? null : notReviewable(appointment);
        return new Invitation(appointment.getServiceName(), appointment.getStartAt(), firstName(appointment.getClient().getFullName()),
                existing.isEmpty() && reason == null, reason, existing.map(ReviewService::view).orElse(null));
    }

    @Transactional
    public ReviewView submit(String token, int rating, String comment) {
        AppointmentEntity appointment = byToken(token);
        if (reviews.findByAppointmentId(appointment.getId()).isPresent()) {
            throw ApplicationException.conflict("You already reviewed this visit. Thank you!");
        }
        String reason = notReviewable(appointment);
        if (reason != null) {
            throw ApplicationException.conflict(reason);
        }
        if (rating < 1 || rating > 5) {
            throw ApplicationException.badRequest("Choose between 1 and 5 stars.");
        }
        String text = comment == null ? null : comment.trim();
        if (text != null && text.length() > MAX_COMMENT) {
            throw ApplicationException.badRequest("Keep the review under " + MAX_COMMENT + " characters.");
        }
        ReviewEntity review = new ReviewEntity();
        review.setAppointmentId(appointment.getId());
        review.setRating(rating);
        review.setComment(text == null || text.isEmpty() ? null : text);
        review.setAuthorName(firstName(appointment.getClient().getFullName()));
        review.setClientName(appointment.getClient().getFullName());
        review.setServiceName(appointment.getServiceName());
        review.setAppointmentStartAt(appointment.getStartAt());
        review.setCreatedAt(clock.instant());
        return view(reviews.save(review));
    }

    @Transactional(readOnly = true)
    public List<ReviewView> publicList(int limit) {
        return reviews.findByHiddenFalseOrderByCreatedAtDesc(PageRequest.of(0, Math.max(1, Math.min(limit, 50)))).stream()
                .map(ReviewService::view).toList();
    }

    @Transactional(readOnly = true)
    public ReviewSummary summary() {
        int count = reviews.countVisible();
        return new ReviewSummary(count == 0 ? 0 : Math.round(reviews.averageVisible() * 10) / 10.0, count);
    }

    @Transactional(readOnly = true)
    public List<ReviewView> ownerList() {
        return reviews.findAllByOrderByCreatedAtDesc().stream().map(ReviewService::view).toList();
    }

    @Transactional
    public ReviewView setHidden(UUID id, boolean hidden) {
        ReviewEntity review = find(id);
        review.setHidden(hidden);
        return view(reviews.save(review));
    }

    /** Sets the owner's public reply; blank removes it. */
    @Transactional
    public ReviewView reply(UUID id, String reply) {
        ReviewEntity review = find(id);
        String text = reply == null ? "" : reply.trim();
        if (text.length() > MAX_REPLY) {
            throw ApplicationException.badRequest("Keep the reply under " + MAX_REPLY + " characters.");
        }
        review.setOwnerReply(text.isEmpty() ? null : text);
        review.setOwnerRepliedAt(text.isEmpty() ? null : clock.instant());
        return view(reviews.save(review));
    }

    private ReviewEntity find(UUID id) {
        return reviews.findById(id).orElseThrow(() -> ApplicationException.notFound("Review not found."));
    }

    private AppointmentEntity byToken(String token) {
        return appointments.findByCancelToken(token).orElseThrow(() -> ApplicationException.notFound("This review link is not valid."));
    }

    private static String notReviewable(AppointmentEntity appointment) {
        return appointment.getStatus() == AppointmentStatus.COMPLETED ? null : "You can review this visit once it has taken place.";
    }

    private static String firstName(String full) {
        String trimmed = full == null ? "" : full.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    private static ReviewView view(ReviewEntity r) {
        return new ReviewView(r.getId(), r.getAppointmentId(), r.getRating(), r.getComment(), r.getAuthorName(), r.getClientName(),
                r.getServiceName(), r.getAppointmentStartAt(), r.getCreatedAt(), r.isHidden(), r.getOwnerReply(), r.getOwnerRepliedAt());
    }
}
