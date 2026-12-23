package za.co.kasiconnect.common.audit;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AuditLog {

    public record Entry(UUID actorId, String action, String targetType, UUID targetId, String reason,
            Instant createdAt) {
    }

    private final JdbcClient jdbc;

    public AuditLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void record(UUID actorId, String action, String targetType, UUID targetId, String reason) {
        jdbc.sql("INSERT INTO audit_logs (id, actor_id, action, target_type, target_id, reason, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)")
                .params(UUID.randomUUID(), actorId, action, targetType, targetId, reason,
                        Timestamp.from(Instant.now()))
                .update();
    }

    public List<Entry> latest(int limit, long offset) {
        return jdbc.sql("SELECT * FROM audit_logs ORDER BY created_at DESC LIMIT ? OFFSET ?")
                .params(limit, offset)
                .query((rs, row) -> new Entry(rs.getObject("actor_id", UUID.class), rs.getString("action"),
                        rs.getString("target_type"), rs.getObject("target_id", UUID.class), rs.getString("reason"),
                        rs.getTimestamp("created_at").toInstant()))
                .list();
    }

    public long count() {
        return jdbc.sql("SELECT count(*) FROM audit_logs").query(Long.class).single();
    }
}
