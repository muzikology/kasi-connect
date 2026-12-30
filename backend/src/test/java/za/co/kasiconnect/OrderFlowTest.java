package za.co.kasiconnect;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.JsonNode;

import za.co.kasiconnect.orders.OrderService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderFlowTest extends ApiTestSupport {

    @Autowired
    OrderService orders;

    private Session admin() throws Exception {
        String phone = newPhone();
        signIn(phone);
        jdbc.update("INSERT INTO user_roles SELECT id, 'ADMIN' FROM users WHERE phone = ?", phone);
        Session first = signIn(phone);
        String secret = body(call(HttpMethod.POST, "/admin/mfa/setup", first, null))
                .path("secret").asString();
        JsonNode tokens = body(call(HttpMethod.POST, "/admin/mfa/verify", first,
                Map.of("code", Authenticator.code(secret))));
        return new Session(phone, tokens.path("accessToken").asString(), tokens.path("refreshToken").asString());
    }

    private UUID category(String slug) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE slug = ?", UUID.class, slug);
    }

    private String publishedBusiness(Session owner, Session admin, String name) throws Exception {
        Map<String, Object> request = Map.of(
                "name", name,
                "categoryIds", List.of(category("kota")),
                "offersDelivery", true,
                "offersCollection", true,
                "homeBased", false,
                "phone", "0825550100",
                "location", Map.of(
                        "latitude", -26.24811,
                        "longitude", 27.85433,
                        "suburb", "Soweto"));
        String id = body(call(HttpMethod.POST, "/my/businesses", owner, request)
                .andExpect(status().isCreated())).path("id").asString();
        call(HttpMethod.POST, "/my/businesses/" + id + "/items", owner,
                Map.of("type", "PRODUCT", "name", "Kota special", "price", 35.50, "available", true))
                .andExpect(status().isOk());
        call(HttpMethod.PUT, "/my/businesses/" + id + "/hours", owner,
                Map.of("hours", List.of(
                        Map.of("day", 1, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 2, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 3, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 4, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 5, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 6, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 7, "opens", "00:00:00", "closes", "00:00:00"))))
                .andExpect(status().isOk());
        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", owner, null).andExpect(status().isOk());
        long version = body(call(HttpMethod.GET, "/my/businesses/" + id, owner, null))
                .path("version").asLong();
        call(HttpMethod.POST, "/admin/businesses/" + id + "/actions/APPROVE", admin,
                Map.of("reason", "Order flow fixture", "version", version))
                .andExpect(status().isOk());
        return id;
    }

    private UUID itemId(String businessId) {
        return jdbc.queryForObject(
                "SELECT id FROM catalogue_items WHERE business_id = ?::uuid",
                UUID.class,
                businessId);
    }

    private Map<String, Object> order(String id, String businessId, UUID itemId) {
        return Map.of(
                "id", id,
                "businessId", businessId,
                "fulfillment", "COLLECTION",
                "items", List.of(Map.of("itemId", itemId, "quantity", 2)));
    }

    private JsonNode submit(Session customer, String id, String businessId, UUID itemId) throws Exception {
        return body(call(HttpMethod.POST, "/my/orders", customer, order(id, businessId, itemId))
                .andExpect(status().isCreated()));
    }

    @Test
    void authenticatedCustomerCanCreateAnIdempotentOrderWithPriceSnapshots() throws Exception {
        Session admin = admin();
        Session owner = signIn(newPhone());
        String businessId = publishedBusiness(owner, admin, "Orders Kitchen");
        UUID itemId = itemId(businessId);
        Session customer = signIn(newPhone());
        String requestId = UUID.randomUUID().toString();

        JsonNode created = submit(customer, requestId, businessId, itemId);
        JsonNode retried = submit(customer, requestId, businessId, itemId);

        assertThat(created.path("status").asString()).isEqualTo("SUBMITTED");
        assertThat(created.path("items").get(0).path("unitPrice").decimalValue())
                .isEqualByComparingTo("35.50");
        assertThat(Duration.between(
                Instant.parse(created.path("createdAt").asString()),
                Instant.parse(created.path("expiresAt").asString())))
                .isEqualTo(Duration.ofMinutes(15));
        assertThat(retried.path("id").asString()).isEqualTo(requestId);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM orders WHERE id = ?::uuid", Integer.class, requestId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM order_status_history WHERE order_id = ?::uuid", Integer.class, requestId))
                .isEqualTo(1);
        Map<String, Object> changedRequest = new java.util.HashMap<>(order(requestId, businessId, itemId));
        changedRequest.put("fulfillment", "DELIVERY");
        call(HttpMethod.POST, "/my/orders", customer, changedRequest)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
    }

    @Test
    void merchantAndCustomerCanOnlyPerformTheirAllowedTransitions() throws Exception {
        Session admin = admin();
        Session owner = signIn(newPhone());
        String businessId = publishedBusiness(owner, admin, "Transition Kitchen");
        UUID itemId = itemId(businessId);
        Session customer = signIn(newPhone());
        String orderId = UUID.randomUUID().toString();
        submit(customer, orderId, businessId, itemId);

        call(HttpMethod.GET, "/my/business-orders/" + orderId, owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerPhone").value(customer.phone()));
        call(HttpMethod.POST, "/my/orders/" + orderId + "/actions", customer,
                Map.of("action", "READY"))
                .andExpect(status().isConflict());
        call(HttpMethod.POST, "/my/orders/" + orderId + "/actions", owner,
                Map.of("action", "ACCEPT"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        call(HttpMethod.POST, "/my/orders/" + orderId + "/actions", customer,
                Map.of("action", "CANCEL"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CANCELLATION_REASON_REQUIRED"));
        call(HttpMethod.POST, "/my/orders/" + orderId + "/actions", customer,
                Map.of("action", "CANCEL", "reason", "Plans changed"))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        String completedOrderId = UUID.randomUUID().toString();
        submit(customer, completedOrderId, businessId, itemId);
        call(HttpMethod.POST, "/my/orders/" + completedOrderId + "/actions", owner,
                Map.of("action", "ACCEPT")).andExpect(jsonPath("$.status").value("ACCEPTED"));
        call(HttpMethod.POST, "/my/orders/" + completedOrderId + "/actions", owner,
                Map.of("action", "READY")).andExpect(jsonPath("$.status").value("READY"));
        call(HttpMethod.POST, "/my/orders/" + completedOrderId + "/actions", owner,
                Map.of("action", "COMPLETE")).andExpect(jsonPath("$.status").value("COMPLETED"));
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM order_status_history WHERE order_id = ?::uuid",
                Integer.class,
                orderId)).isEqualTo(3);
    }

    @Test
    void orderNotificationsReachTheOtherParticipantAndArePrivateAndReadable() throws Exception {
        Session admin = admin();
        Session owner = signIn(newPhone());
        String businessId = publishedBusiness(owner, admin, "Notification Kitchen");
        UUID itemId = itemId(businessId);
        Session customer = signIn(newPhone());
        String orderId = UUID.randomUUID().toString();
        submit(customer, orderId, businessId, itemId);

        JsonNode ownerInbox = body(call(HttpMethod.GET, "/my/notifications", owner, null))
                .path("notifications");
        assertThat(ownerInbox.size()).isEqualTo(1);
        assertThat(ownerInbox.get(0).path("type").asString()).isEqualTo("ORDER_SUBMITTED");
        assertThat(ownerInbox.get(0).path("recipientRole").asString()).isEqualTo("MERCHANT");
        assertThat(body(call(HttpMethod.GET, "/my/notifications", customer, null))
                .path("notifications").size()).isZero();

        call(HttpMethod.POST, "/my/orders/" + orderId + "/actions", owner, Map.of("action", "ACCEPT"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        JsonNode customerInbox = body(call(HttpMethod.GET, "/my/notifications", customer, null));
        assertThat(customerInbox.path("unreadCount").asLong()).isEqualTo(1);
        assertThat(customerInbox.path("notifications").get(0).path("type").asString())
                .isEqualTo("ORDER_ACCEPTED");
        assertThat(customerInbox.path("notifications").get(0).path("recipientRole").asString())
                .isEqualTo("CUSTOMER");

        String ownerNotificationId = ownerInbox.get(0).path("id").asString();
        JsonNode read = body(call(HttpMethod.POST, "/my/notifications/" + ownerNotificationId + "/read", owner, null));
        assertThat(read.path("readAt").asString()).isNotBlank();
        assertThat(body(call(HttpMethod.GET, "/my/notifications", owner, null)).path("unreadCount").asLong())
                .isZero();
        Session other = signIn(newPhone());
        call(HttpMethod.POST, "/my/notifications/" + ownerNotificationId + "/read", other, null)
                .andExpect(status().isNotFound());

        JsonNode export = body(call(HttpMethod.GET, "/me/export", customer, null));
        assertThat(export.path("notifications").size()).isEqualTo(1);
        assertThat(export.path("notifications").get(0).path("type").asString()).isEqualTo("ORDER_ACCEPTED");
    }

    @Test
    void closedBusinessRejectsOrdersAndExpiredRequestsAreRecorded() throws Exception {
        Session admin = admin();
        Session owner = signIn(newPhone());
        String businessId = publishedBusiness(owner, admin, "Closing Kitchen");
        UUID itemId = itemId(businessId);
        call(HttpMethod.PUT, "/my/businesses/" + businessId + "/hours", owner, Map.of("hours", List.of()))
                .andExpect(status().isOk());
        Session customer = signIn(newPhone());

        call(HttpMethod.POST, "/my/orders", customer,
                order(UUID.randomUUID().toString(), businessId, itemId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BUSINESS_CLOSED"));

        call(HttpMethod.PUT, "/my/businesses/" + businessId + "/hours", owner,
                Map.of("hours", List.of(
                        Map.of("day", 1, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 2, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 3, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 4, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 5, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 6, "opens", "00:00:00", "closes", "00:00:00"),
                        Map.of("day", 7, "opens", "00:00:00", "closes", "00:00:00"))))
                .andExpect(status().isOk());
        String orderId = UUID.randomUUID().toString();
        submit(customer, orderId, businessId, itemId);
        jdbc.update("UPDATE orders SET expires_at = now() - interval '1 second' WHERE id = ?::uuid", orderId);

        orders.expireUnansweredOrders();

        call(HttpMethod.GET, "/my/orders/" + orderId, customer, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"));
        assertThat(jdbc.queryForObject(
                "SELECT actor_type FROM order_status_history WHERE order_id = ?::uuid ORDER BY created_at DESC LIMIT 1",
                String.class,
                orderId)).isEqualTo("SYSTEM");
        JsonNode inbox = body(call(HttpMethod.GET, "/my/notifications", customer, null));
        assertThat(inbox.path("notifications").get(0).path("type").asString()).isEqualTo("ORDER_EXPIRED");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE order_id = ?::uuid AND user_id = ?::uuid",
                Integer.class,
                orderId,
                body(call(HttpMethod.GET, "/me", customer, null)).path("id").asString()))
                .isEqualTo(1);
    }

    @Test
    void anotherCustomerCannotReadOrReuseAnOrderId() throws Exception {
        Session admin = admin();
        Session owner = signIn(newPhone());
        String businessId = publishedBusiness(owner, admin, "Private Order Kitchen");
        UUID itemId = itemId(businessId);
        Session customer = signIn(newPhone());
        String orderId = UUID.randomUUID().toString();
        submit(customer, orderId, businessId, itemId);
        Session other = signIn(newPhone());

        call(HttpMethod.GET, "/my/orders/" + orderId, other, null).andExpect(status().isNotFound());
        call(HttpMethod.POST, "/my/orders", other, order(orderId, businessId, itemId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_ID_TAKEN"));
    }
}
