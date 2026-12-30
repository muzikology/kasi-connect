package za.co.kasiconnect.orders;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import za.co.kasiconnect.orders.OrderDtos.Fulfillment;

@Repository
class OrderRepository {

    private final JdbcClient jdbc;

    OrderRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    record BusinessForOrder(UUID id, UUID ownerId, String name, String status, boolean offersDelivery,
            boolean offersCollection) {
    }

    record ItemForOrder(UUID id, String name, BigDecimal price, String currency, boolean available) {
    }

    record OrderRow(UUID id, UUID customerId, UUID businessId, String businessName, String requestHash,
            String status, Fulfillment fulfillment, Instant expiresAt, Instant createdAt) {
    }

    record ItemRow(UUID id, String name, int quantity, BigDecimal unitPrice, String currency) {
    }

    record HistoryRow(String fromStatus, String toStatus, String actorType, String reason, Instant createdAt) {
    }

    record CustomerContact(String name, String phone) {
    }

    Optional<BusinessForOrder> lockBusiness(UUID id) {
        return jdbc.sql("""
                SELECT id, owner_id, name, status, offers_delivery, offers_collection
                FROM businesses WHERE id = :id FOR UPDATE
                """)
                .param("id", id)
                .query((rs, row) -> new BusinessForOrder(
                        rs.getObject("id", UUID.class),
                        rs.getObject("owner_id", UUID.class),
                        rs.getString("name"),
                        rs.getString("status"),
                        rs.getBoolean("offers_delivery"),
                        rs.getBoolean("offers_collection")))
                .optional();
    }

    List<LocalTime[]> hours(UUID businessId, int day) {
        return jdbc.sql("SELECT opens, closes FROM business_hours WHERE business_id = :id AND day_of_week = :day")
                .params(Map.of("id", businessId, "day", day))
                .query((rs, row) -> new LocalTime[] {
                        rs.getTime("opens").toLocalTime(), rs.getTime("closes").toLocalTime()
                })
                .list();
    }

    List<ItemForOrder> items(UUID businessId, List<UUID> itemIds) {
        return jdbc.sql("""
                SELECT id, name, price, currency, available
                FROM catalogue_items
                WHERE business_id = :businessId AND id IN (:itemIds)
                """)
                .param("businessId", businessId)
                .param("itemIds", itemIds)
                .query((rs, row) -> new ItemForOrder(
                        rs.getObject("id", UUID.class),
                        rs.getString("name"),
                        rs.getBigDecimal("price"),
                        rs.getString("currency"),
                        rs.getBoolean("available")))
                .list();
    }

    Optional<OrderRow> find(UUID id) {
        return jdbc.sql("SELECT * FROM orders WHERE id = :id")
                .param("id", id)
                .query(OrderRepository::order)
                .optional();
    }

    Optional<OrderRow> lockOrder(UUID id) {
        return jdbc.sql("SELECT * FROM orders WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(OrderRepository::order)
                .optional();
    }

    boolean insertOrder(OrderRow order) {
        return jdbc.sql("""
                INSERT INTO orders (id, customer_id, business_id, business_name, request_hash, status,
                                    fulfillment, expires_at, created_at, updated_at, version)
                VALUES (:id, :customerId, :businessId, :businessName, :requestHash, 'SUBMITTED',
                        :fulfillment, :expiresAt, :createdAt, :createdAt, 0)
                ON CONFLICT (id) DO NOTHING
                RETURNING id
                """)
                .params(Map.of(
                        "id", order.id(),
                        "customerId", order.customerId(),
                        "businessId", order.businessId(),
                        "businessName", order.businessName(),
                        "requestHash", order.requestHash(),
                        "fulfillment", order.fulfillment().name(),
                        "expiresAt", Timestamp.from(order.expiresAt()),
                        "createdAt", Timestamp.from(order.createdAt())))
                .query(UUID.class)
                .optional()
                .isPresent();
    }

    void insertItem(UUID orderId, UUID itemId, String name, int quantity, BigDecimal price, String currency) {
        jdbc.sql("""
                INSERT INTO order_items (id, order_id, source_item_id, item_name, quantity, unit_price, currency)
                VALUES (:id, :orderId, :itemId, :name, :quantity, :price, :currency)
                """)
                .params(Map.of(
                        "id", UUID.randomUUID(),
                        "orderId", orderId,
                        "itemId", itemId,
                        "name", name,
                        "quantity", quantity,
                        "price", price,
                        "currency", currency))
                .update();
    }

    int transition(UUID id, String from, String to, Instant now) {
        return jdbc.sql("""
                UPDATE orders SET status = :to, updated_at = :now, version = version + 1
                WHERE id = :id AND status = :from
                """)
                .params(Map.of("id", id, "from", from, "to", to, "now", Timestamp.from(now)))
                .update();
    }

    void insertHistory(UUID orderId, String from, String to, String actorType, UUID actorId, String reason,
            Instant createdAt) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("id", UUID.randomUUID());
        parameters.put("orderId", orderId);
        parameters.put("from", from);
        parameters.put("to", to);
        parameters.put("actorType", actorType);
        parameters.put("actorId", actorId);
        parameters.put("reason", reason);
        parameters.put("createdAt", Timestamp.from(createdAt));
        jdbc.sql("""
                INSERT INTO order_status_history (id, order_id, from_status, to_status, actor_type, actor_id, reason,
                                                  created_at)
                VALUES (:id, :orderId, :from, :to, :actorType, :actorId, :reason, :createdAt)
                """)
                .params(parameters)
                .update();
    }

    List<OrderRow> customerOrders(UUID customerId) {
        return jdbc.sql("SELECT * FROM orders WHERE customer_id = :id ORDER BY created_at DESC LIMIT 100")
                .param("id", customerId)
                .query(OrderRepository::order)
                .list();
    }

    List<OrderRow> merchantOrders(UUID ownerId) {
        return jdbc.sql("""
                SELECT o.* FROM orders o
                JOIN businesses b ON b.id = o.business_id
                WHERE b.owner_id = :id
                ORDER BY o.created_at DESC LIMIT 100
                """)
                .param("id", ownerId)
                .query(OrderRepository::order)
                .list();
    }

    List<ItemRow> items(UUID orderId) {
        return jdbc.sql("SELECT * FROM order_items WHERE order_id = :id ORDER BY item_name, id")
                .param("id", orderId)
                .query((rs, row) -> new ItemRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("item_name"),
                        rs.getInt("quantity"),
                        rs.getBigDecimal("unit_price"),
                        rs.getString("currency")))
                .list();
    }

    List<HistoryRow> history(UUID orderId) {
        return jdbc.sql("SELECT * FROM order_status_history WHERE order_id = :id ORDER BY created_at, id")
                .param("id", orderId)
                .query((rs, row) -> new HistoryRow(
                        rs.getString("from_status"),
                        rs.getString("to_status"),
                        rs.getString("actor_type"),
                        rs.getString("reason"),
                        rs.getTimestamp("created_at").toInstant()))
                .list();
    }

    Optional<CustomerContact> customerContact(UUID customerId) {
        return jdbc.sql("SELECT display_name, phone FROM users WHERE id = :id")
                .param("id", customerId)
                .query((rs, row) -> new CustomerContact(rs.getString("display_name"), rs.getString("phone")))
                .optional();
    }

    boolean isBusinessOwner(UUID businessId, UUID userId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM businesses WHERE id = :businessId AND owner_id = :userId)")
                .params(Map.of("businessId", businessId, "userId", userId))
                .query(Boolean.class)
                .single();
    }

    Optional<UUID> businessOwner(UUID businessId) {
        return jdbc.sql("SELECT owner_id FROM businesses WHERE id = :businessId")
                .param("businessId", businessId)
                .query(UUID.class)
                .optional();
    }

    List<OrderRow> submittedBefore(Instant now, int limit) {
        return jdbc.sql("""
                SELECT * FROM orders WHERE status = 'SUBMITTED' AND expires_at <= :now
                ORDER BY expires_at LIMIT :limit FOR UPDATE SKIP LOCKED
                """)
                .params(Map.of("now", Timestamp.from(now), "limit", limit))
                .query(OrderRepository::order)
                .list();
    }

    private static OrderRow order(ResultSet rs, int row) throws SQLException {
        return new OrderRow(
                rs.getObject("id", UUID.class),
                rs.getObject("customer_id", UUID.class),
                rs.getObject("business_id", UUID.class),
                rs.getString("business_name"),
                rs.getString("request_hash"),
                rs.getString("status"),
                Fulfillment.valueOf(rs.getString("fulfillment")),
                rs.getTimestamp("expires_at").toInstant(),
                rs.getTimestamp("created_at").toInstant());
    }
}
