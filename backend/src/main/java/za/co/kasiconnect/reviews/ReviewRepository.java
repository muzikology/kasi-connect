package za.co.kasiconnect.reviews;

import java.sql.Timestamp;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import za.co.kasiconnect.reviews.ReviewDtos.AdminReview;
import za.co.kasiconnect.reviews.ReviewDtos.OwnReview;
import za.co.kasiconnect.reviews.ReviewDtos.PublicReview;
import za.co.kasiconnect.reviews.ReviewDtos.ReviewStats;
import za.co.kasiconnect.reviews.ReviewDtos.Status;

@Repository
public class ReviewRepository {

    private record Aggregate(BigDecimal average, long count) {
    }

    private final JdbcClient jdbc;

    public ReviewRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    record OrderRow(UUID id, UUID customerId, UUID businessId, String businessName, String status) {
    }

    Optional<OrderRow> lockOrder(UUID id) {
        return jdbc.sql("""
                SELECT o.id, o.customer_id, o.business_id, o.business_name, o.status
                FROM orders o WHERE o.id = :id FOR UPDATE
                """)
                .param("id", id)
                .query((rs, row) -> new OrderRow(rs.getObject("id", UUID.class),
                        rs.getObject("customer_id", UUID.class), rs.getObject("business_id", UUID.class),
                        rs.getString("business_name"), rs.getString("status")))
                .optional();
    }

    Optional<OrderRow> order(UUID id) {
        return jdbc.sql("""
                SELECT o.id, o.customer_id, o.business_id, o.business_name, o.status
                FROM orders o WHERE o.id = :id
                """)
                .param("id", id)
                .query((rs, row) -> new OrderRow(rs.getObject("id", UUID.class),
                        rs.getObject("customer_id", UUID.class), rs.getObject("business_id", UUID.class),
                        rs.getString("business_name"), rs.getString("status")))
                .optional();
    }

    Optional<OwnReview> byOrder(UUID orderId) {
        return jdbc.sql("SELECT * FROM reviews WHERE order_id = :orderId")
                .param("orderId", orderId)
                .query(ReviewRepository::ownReview)
                .optional();
    }

    Optional<OwnReview> byOrderAndCustomer(UUID orderId, UUID customerId) {
        return jdbc.sql("SELECT * FROM reviews WHERE order_id = :orderId AND customer_id = :customerId")
                .params(Map.of("orderId", orderId, "customerId", customerId))
                .query(ReviewRepository::ownReview)
                .optional();
    }

    OwnReview insert(UUID orderId, UUID customerId, UUID businessId, int rating, String comment, Instant now) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("id", UUID.randomUUID());
        parameters.put("orderId", orderId);
        parameters.put("customerId", customerId);
        parameters.put("businessId", businessId);
        parameters.put("rating", rating);
        parameters.put("comment", comment);
        parameters.put("createdAt", Timestamp.from(now));
        return jdbc.sql("""
                INSERT INTO reviews (id, order_id, customer_id, business_id, rating, comment, status, created_at)
                VALUES (:id, :orderId, :customerId, :businessId, :rating, :comment, 'PENDING', :createdAt)
                RETURNING *
                """)
                .params(parameters)
                .query(ReviewRepository::ownReview)
                .single();
    }

    List<AdminReview> pending(int limit, long offset) {
        return jdbc.sql("""
                SELECT r.id, r.order_id, r.business_id, b.name AS business_name, r.rating, r.comment, r.status,
                       r.created_at
                FROM reviews r
                JOIN businesses b ON b.id = r.business_id
                WHERE r.status = 'PENDING'
                ORDER BY r.created_at, r.id
                LIMIT :limit OFFSET :offset
                """)
                .params(Map.of("limit", limit, "offset", offset))
                .query((rs, row) -> new AdminReview(rs.getObject("id", UUID.class),
                        rs.getObject("order_id", UUID.class), rs.getObject("business_id", UUID.class),
                        rs.getString("business_name"), rs.getInt("rating"), rs.getString("comment"),
                        rs.getString("status"), rs.getTimestamp("created_at").toInstant()))
                .list();
    }

    long pendingCount() {
        return jdbc.sql("SELECT count(*) FROM reviews WHERE status = 'PENDING'").query(Long.class).single();
    }

    Optional<OwnReview> lockReview(UUID id) {
        return jdbc.sql("SELECT * FROM reviews WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(ReviewRepository::ownReview)
                .optional();
    }

    int decide(UUID id, Status status, String reason, UUID moderator, Instant at) {
        return jdbc.sql("""
                UPDATE reviews
                SET status = :status, moderation_reason = :reason, moderated_by = :moderator, moderated_at = :at
                WHERE id = :id AND status = 'PENDING'
                """)
                .params(Map.of("id", id, "status", status.name(), "reason", reason, "moderator", moderator,
                        "at", Timestamp.from(at)))
                .update();
    }

    public ReviewStats publicStats(UUID businessId) {
        Aggregate aggregate = jdbc.sql("""
                SELECT avg(rating) AS average_rating, count(*) AS review_count
                FROM reviews WHERE business_id = :businessId AND status = 'APPROVED'
                """)
                .param("businessId", businessId)
                .query((rs, row) -> new Aggregate(rs.getBigDecimal("average_rating"), rs.getLong("review_count")))
                .single();
        List<PublicReview> reviews = jdbc.sql("""
                SELECT rating, comment, created_at FROM reviews
                WHERE business_id = :businessId AND status = 'APPROVED'
                ORDER BY created_at DESC, id DESC LIMIT 50
                """)
                .param("businessId", businessId)
                .query((rs, row) -> new PublicReview(rs.getInt("rating"), rs.getString("comment"),
                        rs.getTimestamp("created_at").toInstant()))
                .list();
        return new ReviewStats(aggregate.average(), aggregate.count(), reviews);
    }

    private static OwnReview ownReview(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        Timestamp moderatedAt = rs.getTimestamp("moderated_at");
        return new OwnReview(rs.getObject("id", UUID.class), rs.getObject("order_id", UUID.class),
                rs.getInt("rating"), rs.getString("comment"), Status.valueOf(rs.getString("status")),
                rs.getString("moderation_reason"), rs.getTimestamp("created_at").toInstant(),
                moderatedAt == null ? null : moderatedAt.toInstant());
    }
}
