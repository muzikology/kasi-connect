package za.co.kasiconnect.reviews;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.audit.AuditLog;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.reviews.ReviewDtos.Action;
import za.co.kasiconnect.reviews.ReviewDtos.AdminReview;
import za.co.kasiconnect.reviews.ReviewDtos.Decision;
import za.co.kasiconnect.reviews.ReviewDtos.Status;

@Service
public class ReviewModerationService {

    private final ReviewRepository repository;
    private final AuditLog audit;
    private final Clock clock;

    ReviewModerationService(ReviewRepository repository, AuditLog audit, Clock clock) {
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<AdminReview> pending(int page, int size) {
        long total = repository.pendingCount();
        List<AdminReview> reviews = repository.pending(size, (long) page * size);
        return new PageImpl<>(reviews, PageRequest.of(page, size), total);
    }

    @Transactional
    public void decide(UUID id, Decision decision, UUID adminId) {
        var review = repository.lockReview(id).orElseThrow(ReviewModerationService::notFound);
        if (review.status() != Status.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "REVIEW_ALREADY_MODERATED",
                    "This review has already been moderated.");
        }
        String reason = decision.reason().strip();
        Status status = decision.action() == Action.APPROVE ? Status.APPROVED : Status.REJECTED;
        Instant now = Instant.now(clock);
        if (repository.decide(id, status, reason, adminId, now) != 1) {
            throw new ApiException(HttpStatus.CONFLICT, "REVIEW_ALREADY_MODERATED",
                    "This review has already been moderated.");
        }
        audit.record(adminId, "REVIEW_" + status.name(), "REVIEW", id, reason);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "This resource was not found.");
    }
}
