package za.co.kasiconnect.analytics;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import za.co.kasiconnect.analytics.MerchantAnalyticsDtos.OrderCounts;

@Repository
class MerchantAnalyticsRepository {

    private final JdbcClient jdbc;

    MerchantAnalyticsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean isBusinessOwner(UUID businessId, UUID ownerId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM businesses WHERE id = :businessId AND owner_id = :ownerId)")
                .params(Map.of("businessId", businessId, "ownerId", ownerId))
                .query(Boolean.class)
                .single();
    }

    MerchantAnalyticsDtos.MerchantAnalytics aggregate(UUID businessId, int periodDays, Instant from, Instant to) {
        Map<String, Object> params = Map.of(
                "businessId", businessId,
                "from", Timestamp.from(from),
                "to", Timestamp.from(to));
        EnquiryCounts enquiries = jdbc.sql("""
                SELECT count(*) AS total,
                       count(*) FILTER (WHERE status = 'OPEN') AS open,
                       count(*) FILTER (WHERE status = 'HANDLED') AS handled
                FROM enquiries
                WHERE business_id = :businessId AND created_at >= :from AND created_at < :to
                """)
                .params(params)
                .query((rs, row) -> new EnquiryCounts(rs.getLong("total"), rs.getLong("open"),
                        rs.getLong("handled")))
                .single();

        OrderCounts orders = jdbc.sql("""
                SELECT count(*) FILTER (WHERE status = 'SUBMITTED') AS submitted,
                       count(*) FILTER (WHERE status = 'ACCEPTED') AS accepted,
                       count(*) FILTER (WHERE status = 'REJECTED') AS rejected,
                       count(*) FILTER (WHERE status = 'CANCELLED') AS cancelled,
                       count(*) FILTER (WHERE status = 'EXPIRED') AS expired,
                       count(*) FILTER (WHERE status = 'READY') AS ready,
                       count(*) FILTER (WHERE status = 'COMPLETED') AS completed
                FROM orders
                WHERE business_id = :businessId AND created_at >= :from AND created_at < :to
                """)
                .params(params)
                .query((rs, row) -> new OrderCounts(
                        rs.getLong("submitted"),
                        rs.getLong("accepted"),
                        rs.getLong("rejected"),
                        rs.getLong("cancelled"),
                        rs.getLong("expired"),
                        rs.getLong("ready"),
                        rs.getLong("completed")))
                .single();

        long favourites = jdbc.sql("SELECT count(*) FROM favourites WHERE business_id = :businessId")
                .param("businessId", businessId)
                .query(Long.class)
                .single();
        ReviewAggregate reviews = jdbc.sql("""
                SELECT avg(rating) AS average, count(*) AS total
                FROM reviews WHERE business_id = :businessId AND status = 'APPROVED'
                """)
                .param("businessId", businessId)
                .query((rs, row) -> new ReviewAggregate(rs.getBigDecimal("average"), rs.getLong("total")))
                .single();

        return new MerchantAnalyticsDtos.MerchantAnalytics(
                periodDays, from, to, enquiries.total(), enquiries.open(), enquiries.handled(),
                orders, favourites, reviews.average(), reviews.count());
    }

    private record EnquiryCounts(long total, long open, long handled) {
    }

    private record ReviewAggregate(BigDecimal average, long count) {
    }
}
