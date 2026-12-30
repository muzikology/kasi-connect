package za.co.kasiconnect.notifications;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import za.co.kasiconnect.notifications.NotificationDtos.NotificationView;
import za.co.kasiconnect.notifications.NotificationDtos.RecipientRole;
import za.co.kasiconnect.notifications.NotificationDtos.Type;

@Repository
class NotificationRepository {

    private final JdbcClient jdbc;

    NotificationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(UUID orderId, UUID enquiryId, UUID userId, Type type, RecipientRole role, Instant createdAt) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("id", UUID.randomUUID());
        parameters.put("userId", userId);
        parameters.put("orderId", orderId);
        parameters.put("enquiryId", enquiryId);
        parameters.put("type", type.name());
        parameters.put("role", role.name());
        parameters.put("createdAt", Timestamp.from(createdAt));
        jdbc.sql("""
                INSERT INTO notifications
                    (id, user_id, order_id, enquiry_id, notification_type, recipient_role, created_at)
                VALUES (:id, :userId, :orderId, :enquiryId, :type, :role, :createdAt)
                ON CONFLICT DO NOTHING
                """)
                .params(parameters)
                .update();
    }

    List<NotificationView> forUser(UUID userId) {
        return jdbc.sql("""
                SELECT * FROM notifications
                WHERE user_id = :userId
                ORDER BY created_at DESC, id DESC
                LIMIT 100
                """)
                .param("userId", userId)
                .query(NotificationRepository::notification)
                .list();
    }

    long unreadCount(UUID userId) {
        return jdbc.sql("SELECT count(*) FROM notifications WHERE user_id = :userId AND read_at IS NULL")
                .param("userId", userId)
                .query(Long.class)
                .single();
    }

    Optional<NotificationView> markRead(UUID id, UUID userId, Instant readAt) {
        return jdbc.sql("""
                UPDATE notifications SET read_at = COALESCE(read_at, :readAt)
                WHERE id = :id AND user_id = :userId
                RETURNING *
                """)
                .params(Map.of("id", id, "userId", userId, "readAt", Timestamp.from(readAt)))
                .query(NotificationRepository::notification)
                .optional();
    }

    private static NotificationView notification(ResultSet rs, int row) throws SQLException {
        Timestamp readAt = rs.getTimestamp("read_at");
        return new NotificationView(
                rs.getObject("id", UUID.class),
                Type.valueOf(rs.getString("notification_type")),
                rs.getObject("order_id", UUID.class),
                rs.getObject("enquiry_id", UUID.class),
                RecipientRole.valueOf(rs.getString("recipient_role")),
                rs.getTimestamp("created_at").toInstant(),
                readAt == null ? null : readAt.toInstant());
    }
}
