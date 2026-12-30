package za.co.kasiconnect.reviews;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.reviews.ReviewDtos.OrderReview;
import za.co.kasiconnect.reviews.ReviewDtos.OwnReview;
import za.co.kasiconnect.reviews.ReviewDtos.Submission;

@Service
public class ReviewService {

    private final ReviewRepository repository;
    private final Clock clock;

    ReviewService(ReviewRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OrderReview status(UUID orderId, CurrentUser user) {
        ReviewRepository.OrderRow order = repository.order(orderId).orElseThrow(ReviewService::notFound);
        if (!user.id().equals(order.customerId())) {
            throw notFound();
        }
        OwnReview review = repository.byOrderAndCustomer(orderId, user.id()).orElse(null);
        return new OrderReview(orderId, "COMPLETED".equals(order.status()) && order.businessId() != null
                && review == null, review);
    }

    @Transactional
    public OrderReview submit(UUID orderId, Submission submission, CurrentUser user) {
        ReviewRepository.OrderRow order = repository.lockOrder(orderId).orElseThrow(ReviewService::notFound);
        if (!user.id().equals(order.customerId())) {
            throw notFound();
        }
        if (!"COMPLETED".equals(order.status()) || order.businessId() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_NOT_COMPLETED",
                    "A review can only be submitted after the order is completed.");
        }
        if (repository.byOrder(orderId).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "REVIEW_ALREADY_SUBMITTED",
                    "A review has already been submitted for this order.");
        }
        String comment = submission.comment() == null ? null : submission.comment().strip();
        if (comment != null && comment.isEmpty()) {
            comment = null;
        }
        OwnReview review = repository.insert(orderId, user.id(), order.businessId(), submission.rating(), comment,
                Instant.now(clock));
        return new OrderReview(orderId, false, review);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "This resource was not found.");
    }
}
