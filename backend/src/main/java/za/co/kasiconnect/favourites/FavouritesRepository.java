package za.co.kasiconnect.favourites;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class FavouritesRepository {

    private final JdbcClient jdbc;

    FavouritesRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<UUID> lockPublishedBusiness(UUID businessId) {
        return jdbc.sql("""
                SELECT id FROM businesses
                WHERE id = :businessId AND status = 'PUBLISHED'
                FOR SHARE
                """)
                .param("businessId", businessId)
                .query(UUID.class)
                .optional();
    }

    void save(UUID userId, UUID businessId, Instant createdAt) {
        jdbc.sql("""
                INSERT INTO favourites (user_id, business_id, created_at)
                VALUES (:userId, :businessId, :createdAt)
                ON CONFLICT (user_id, business_id) DO NOTHING
                """)
                .params(Map.of(
                        "userId", userId,
                        "businessId", businessId,
                        "createdAt", Timestamp.from(createdAt)))
                .update();
    }

    void remove(UUID userId, UUID businessId) {
        jdbc.sql("DELETE FROM favourites WHERE user_id = :userId AND business_id = :businessId")
                .params(Map.of("userId", userId, "businessId", businessId))
                .update();
    }

    boolean isSaved(UUID userId, UUID businessId) {
        return jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM favourites f
                    JOIN businesses b ON b.id = f.business_id
                    WHERE f.user_id = :userId AND f.business_id = :businessId AND b.status = 'PUBLISHED'
                )
                """)
                .params(Map.of("userId", userId, "businessId", businessId))
                .query(Boolean.class)
                .single();
    }
}
