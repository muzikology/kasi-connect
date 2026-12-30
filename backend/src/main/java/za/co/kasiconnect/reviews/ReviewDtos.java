package za.co.kasiconnect.reviews;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ReviewDtos {

    private ReviewDtos() {
    }

    public enum Status {
        PENDING, APPROVED, REJECTED
    }

    public enum Action {
        APPROVE, REJECT
    }

    public record Submission(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {
    }

    public record OwnReview(UUID id, UUID orderId, int rating, String comment, Status status,
            String moderationReason, Instant createdAt, Instant moderatedAt) {
    }

    public record OrderReview(UUID orderId, boolean eligible, OwnReview review) {
    }

    public record PublicReview(int rating, String comment, Instant createdAt) {
    }

    public record ReviewStats(BigDecimal averageRating, long reviewCount, List<PublicReview> reviews) {
    }

    public record AdminReview(UUID id, UUID orderId, UUID businessId, String businessName, int rating,
            String comment, String status, Instant createdAt) {
    }

    public record Decision(@NotNull Action action, @NotBlank @Size(max = 500) String reason) {
    }
}
