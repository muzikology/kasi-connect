package za.co.kasiconnect.enquiries;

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

@Repository
class EnquiriesRepository {

    private final JdbcClient jdbc;

    EnquiriesRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    record BusinessForEnquiry(UUID id, UUID ownerId, String name) {
    }

    record EnquiryRow(UUID id, UUID customerId, UUID businessId, String businessName, String message,
            String status, Instant createdAt, Instant handledAt) {
    }

    record CustomerContact(String name, String phone) {
    }

    Optional<BusinessForEnquiry> lockPublishedBusiness(UUID businessId) {
        return jdbc.sql("""
                SELECT id, owner_id, name FROM businesses
                WHERE id = :businessId AND status = 'PUBLISHED'
                FOR SHARE
                """)
                .param("businessId", businessId)
                .query((rs, row) -> new BusinessForEnquiry(
                        rs.getObject("id", UUID.class),
                        rs.getObject("owner_id", UUID.class),
                        rs.getString("name")))
                .optional();
    }

    void insert(UUID id, UUID customerId, UUID businessId, String businessName,
            String message, Instant createdAt) {
        jdbc.sql("""
                INSERT INTO enquiries (id, customer_id, business_id, business_name, message, status, created_at)
                VALUES (:id, :customerId, :businessId, :businessName, :message, 'OPEN', :createdAt)
                """)
                .params(Map.of(
                        "id", id,
                        "customerId", customerId,
                        "businessId", businessId,
                        "businessName", businessName,
                        "message", message.strip(),
                        "createdAt", Timestamp.from(createdAt)))
                .update();
    }

    Optional<EnquiryRow> find(UUID id) {
        return jdbc.sql("SELECT * FROM enquiries WHERE id = :id")
                .param("id", id)
                .query(EnquiriesRepository::enquiry)
                .optional();
    }

    Optional<EnquiryRow> lock(UUID id) {
        return jdbc.sql("SELECT * FROM enquiries WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(EnquiriesRepository::enquiry)
                .optional();
    }

    List<EnquiryRow> forCustomer(UUID customerId) {
        return jdbc.sql("""
                SELECT * FROM enquiries WHERE customer_id = :customerId
                ORDER BY created_at DESC, id DESC LIMIT 100
                """)
                .param("customerId", customerId)
                .query(EnquiriesRepository::enquiry)
                .list();
    }

    List<EnquiryRow> forBusinessOwner(UUID ownerId) {
        return jdbc.sql("""
                SELECT e.* FROM enquiries e
                JOIN businesses b ON b.id = e.business_id
                WHERE b.owner_id = :ownerId
                ORDER BY e.created_at DESC, e.id DESC LIMIT 100
                """)
                .param("ownerId", ownerId)
                .query(EnquiriesRepository::enquiry)
                .list();
    }

    boolean isBusinessOwner(UUID businessId, UUID userId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM businesses WHERE id = :businessId AND owner_id = :userId)")
                .params(Map.of("businessId", businessId, "userId", userId))
                .query(Boolean.class)
                .single();
    }

    int markHandled(UUID id, Instant now) {
        return jdbc.sql("""
                UPDATE enquiries SET status = 'HANDLED', handled_at = :now
                WHERE id = :id AND status = 'OPEN'
                """)
                .params(Map.of("id", id, "now", Timestamp.from(now)))
                .update();
    }

    Optional<CustomerContact> customerContact(UUID customerId) {
        return jdbc.sql("SELECT display_name, phone FROM users WHERE id = :id")
                .param("id", customerId)
                .query((rs, row) -> new CustomerContact(rs.getString("display_name"), rs.getString("phone")))
                .optional();
    }

    private static EnquiryRow enquiry(ResultSet rs, int row) throws SQLException {
        Timestamp handledAt = rs.getTimestamp("handled_at");
        return new EnquiryRow(
                rs.getObject("id", UUID.class),
                rs.getObject("customer_id", UUID.class),
                rs.getObject("business_id", UUID.class),
                rs.getString("business_name"),
                rs.getString("message"),
                rs.getString("status"),
                rs.getTimestamp("created_at").toInstant(),
                handledAt == null ? null : handledAt.toInstant());
    }
}
