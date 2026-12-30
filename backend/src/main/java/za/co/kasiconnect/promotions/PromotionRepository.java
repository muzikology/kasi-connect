package za.co.kasiconnect.promotions;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import za.co.kasiconnect.promotions.PromotionDtos.PromotionView;

@Repository
public class PromotionRepository {

    private final JdbcClient jdbc;

    public PromotionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean lockPublishedBusiness(UUID businessId, UUID ownerId) {
        return jdbc.sql("""
                SELECT id FROM businesses
                WHERE id = :businessId AND owner_id = :ownerId AND status = 'PUBLISHED'
                FOR UPDATE
                """)
                .params(Map.of("businessId", businessId, "ownerId", ownerId))
                .query(UUID.class)
                .optional()
                .isPresent();
    }

    boolean businessExistsForOwner(UUID businessId, UUID ownerId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM businesses WHERE id = :businessId AND owner_id = :ownerId)")
                .params(Map.of("businessId", businessId, "ownerId", ownerId))
                .query(Boolean.class)
                .single();
    }

    List<PromotionView> forBusiness(UUID businessId) {
        return jdbc.sql("""
                SELECT p.*,
                       (b.status = 'PUBLISHED' AND p.ended_at IS NULL
                           AND p.starts_at <= now() AND p.ends_at > now()) AS active
                FROM promotions p
                JOIN businesses b ON b.id = p.business_id
                WHERE p.business_id = :businessId
                ORDER BY p.created_at DESC, p.id
                LIMIT 100
                """)
                .param("businessId", businessId)
                .query(PromotionRepository::promotion)
                .list();
    }

    public List<PromotionView> activeForBusiness(UUID businessId) {
        return jdbc.sql("""
                SELECT p.*, true AS active
                FROM promotions p
                JOIN businesses b ON b.id = p.business_id
                WHERE p.business_id = :businessId AND b.status = 'PUBLISHED'
                  AND p.ended_at IS NULL AND p.starts_at <= now() AND p.ends_at > now()
                ORDER BY p.ends_at, p.id
                """)
                .param("businessId", businessId)
                .query(PromotionRepository::promotion)
                .list();
    }

    Optional<PromotionView> lockPromotion(UUID id, UUID businessId) {
        return jdbc.sql("""
                SELECT p.*,
                       (p.ended_at IS NULL AND p.starts_at <= now() AND p.ends_at > now()) AS active
                FROM promotions p
                WHERE p.id = :id AND p.business_id = :businessId
                FOR UPDATE
                """)
                .params(Map.of("id", id, "businessId", businessId))
                .query(PromotionRepository::promotion)
                .optional();
    }

    long countActive(UUID businessId, Instant now) {
        return jdbc.sql("""
                SELECT count(*) FROM promotions
                WHERE business_id = :businessId AND ended_at IS NULL
                  AND starts_at <= :now AND ends_at > :now
                """)
                .params(Map.of("businessId", businessId, "now", Timestamp.from(now)))
                .query(Long.class)
                .single();
    }

    void insert(UUID id, UUID businessId, String title, String description, Instant startsAt,
            Instant endsAt, Instant now) {
        jdbc.sql("""
                INSERT INTO promotions
                    (id, business_id, title, description, starts_at, ends_at, created_at, updated_at)
                VALUES (:id, :businessId, :title, :description, :startsAt, :endsAt, :now, :now)
                """)
                .param("id", id)
                .param("businessId", businessId)
                .param("title", title)
                .param("description", description)
                .param("startsAt", Timestamp.from(startsAt))
                .param("endsAt", Timestamp.from(endsAt))
                .param("now", Timestamp.from(now))
                .update();
    }

    void update(UUID id, String title, String description, Instant endsAt, Instant now) {
        jdbc.sql("""
                UPDATE promotions SET title = :title, description = :description,
                    ends_at = :endsAt, updated_at = :now
                WHERE id = :id
                """)
                .param("id", id)
                .param("title", title)
                .param("description", description)
                .param("endsAt", Timestamp.from(endsAt))
                .param("now", Timestamp.from(now))
                .update();
    }

    void end(UUID id, Instant now) {
        jdbc.sql("UPDATE promotions SET ended_at = :now, updated_at = :now WHERE id = :id AND ended_at IS NULL")
                .params(Map.of("id", id, "now", Timestamp.from(now)))
                .update();
    }

    private static PromotionView promotion(ResultSet rs, int row) throws SQLException {
        Timestamp endedAt = rs.getTimestamp("ended_at");
        return new PromotionView(
                rs.getObject("id", UUID.class),
                rs.getObject("business_id", UUID.class),
                rs.getString("title"),
                rs.getString("description"),
                rs.getTimestamp("starts_at").toInstant(),
                rs.getTimestamp("ends_at").toInstant(),
                endedAt == null ? null : endedAt.toInstant(),
                rs.getTimestamp("created_at").toInstant(),
                rs.getBoolean("active"));
    }
}
