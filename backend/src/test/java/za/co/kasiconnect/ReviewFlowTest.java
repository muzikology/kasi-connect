package za.co.kasiconnect;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReviewFlowTest extends ApiTestSupport {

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

    private String publishedBusiness(Session owner, Session admin) throws Exception {
        String id = body(call(HttpMethod.POST, "/my/businesses", owner, Map.of(
                "name", "Reviews Kitchen",
                "categoryIds", List.of(category("kota")),
                "offersDelivery", true,
                "offersCollection", true,
                "homeBased", false,
                "phone", "0825550199",
                "location", Map.of(
                        "latitude", -26.24811,
                        "longitude", 27.85433,
                        "suburb", "Soweto")))
                .andExpect(status().isCreated())).path("id").asString();
        call(HttpMethod.POST, "/my/businesses/" + id + "/items", owner,
                Map.of("type", "PRODUCT", "name", "Kota special", "price", 35.50, "available", true))
                .andExpect(status().isOk());
        call(HttpMethod.PUT, "/my/businesses/" + id + "/hours", owner, Map.of("hours", List.of(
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
                Map.of("reason", "Review flow fixture", "version", version)).andExpect(status().isOk());
        return id;
    }

    private UUID itemId(String businessId) {
        return jdbc.queryForObject("SELECT id FROM catalogue_items WHERE business_id = ?::uuid",
                UUID.class, businessId);
    }

    private String completedOrder(Session customer, Session owner, String businessId, UUID itemId)
            throws Exception {
        String orderId = UUID.randomUUID().toString();
        call(HttpMethod.POST, "/my/orders", customer, Map.of(
                "id", orderId,
                "businessId", businessId,
                "fulfillment", "COLLECTION",
                "items", List.of(Map.of("itemId", itemId, "quantity", 1))))
                .andExpect(status().isCreated());
        call(HttpMethod.POST, "/my/orders/" + orderId + "/actions", owner, Map.of("action", "ACCEPT"))
                .andExpect(status().isOk());
        call(HttpMethod.POST, "/my/orders/" + orderId + "/actions", owner, Map.of("action", "READY"))
                .andExpect(status().isOk());
        call(HttpMethod.POST, "/my/orders/" + orderId + "/actions", owner, Map.of("action", "COMPLETE"))
                .andExpect(status().isOk());
        return orderId;
    }

    private ResultActions review(String orderId, Session customer, int rating, String comment) throws Exception {
        return call(HttpMethod.POST, "/my/orders/" + orderId + "/review", customer,
                Map.of("rating", rating, "comment", comment));
    }

    @Test
    void completedOrderReviewsRequireOwnershipAndModerationBeforePublicDisplay() throws Exception {
        Session admin = admin();
        Session owner = signIn(newPhone());
        String businessId = publishedBusiness(owner, admin);
        UUID itemId = itemId(businessId);
        Session customer = signIn(newPhone());
        Session stranger = signIn(newPhone());

        String inProgressOrderId = UUID.randomUUID().toString();
        call(HttpMethod.POST, "/my/orders", customer, Map.of(
                "id", inProgressOrderId,
                "businessId", businessId,
                "fulfillment", "COLLECTION",
                "items", List.of(Map.of("itemId", itemId, "quantity", 1))))
                .andExpect(status().isCreated());
        call(HttpMethod.GET, "/my/orders/" + inProgressOrderId + "/review", customer, null)
                .andExpect(jsonPath("$.eligible").value(false));
        review(inProgressOrderId, customer, 5, "Not completed yet")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_COMPLETED"));
        UUID customerId = jdbc.queryForObject("SELECT id FROM users WHERE phone = ?", UUID.class, customer.phone());
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO reviews (id, order_id, customer_id, business_id, rating, status, created_at)
                VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, 5, 'PENDING', ?)
                """, UUID.randomUUID(), inProgressOrderId, customerId, businessId,
                Timestamp.from(Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);

        String firstOrderId = completedOrder(customer, owner, businessId, itemId);
        String secondOrderId = completedOrder(customer, owner, businessId, itemId);

        call(HttpMethod.GET, "/my/orders/" + firstOrderId + "/review", customer, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true));
        call(HttpMethod.GET, "/my/orders/" + firstOrderId + "/review", stranger, null)
                .andExpect(status().isNotFound());
        review(firstOrderId, stranger, 5, "Should not be accepted").andExpect(status().isNotFound());

        JsonNode submitted = body(review(firstOrderId, customer, 4, "Tasty and quick")
                .andExpect(status().isCreated()));
        assertThat(submitted.path("eligible").asBoolean()).isFalse();
        assertThat(submitted.path("review").path("status").asString()).isEqualTo("PENDING");
        review(firstOrderId, customer, 5, "Duplicate").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_ALREADY_SUBMITTED"));
        call(HttpMethod.GET, "/my/orders/" + firstOrderId + "/review", customer, null)
                .andExpect(jsonPath("$.review.status").value("PENDING"));

        JsonNode queue = body(call(HttpMethod.GET, "/admin/reviews?size=50", admin, null)
                .andExpect(status().isOk()));
        assertThat(queue.path("items").size()).isEqualTo(1);
        assertThat(queue.path("items").get(0).path("comment").asString()).isEqualTo("Tasty and quick");
        call(HttpMethod.POST, "/admin/reviews/" + submitted.path("review").path("id").asString() + "/actions",
                owner, Map.of("action", "APPROVE", "reason", "Owner cannot moderate"))
                .andExpect(status().isForbidden());

        String firstReviewId = submitted.path("review").path("id").asString();
        call(HttpMethod.POST, "/admin/reviews/" + firstReviewId + "/actions", admin,
                Map.of("action", "APPROVE", "reason", "Genuine order feedback"))
                .andExpect(status().isNoContent());
        call(HttpMethod.POST, "/admin/reviews/" + firstReviewId + "/actions", admin,
                Map.of("action", "REJECT", "reason", "Second decision"))
                .andExpect(status().isConflict());
        assertThat(jdbc.queryForObject(
                "SELECT reason FROM audit_logs WHERE target_type = 'REVIEW' AND target_id = ?::uuid",
                String.class, firstReviewId)).isEqualTo("Genuine order feedback");

        call(HttpMethod.GET, "/businesses/" + businessId, null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviews.reviewCount").value(1))
                .andExpect(jsonPath("$.reviews.averageRating").value(4.0))
                .andExpect(jsonPath("$.reviews.reviews[0].comment").value("Tasty and quick"));

        String rejectedReviewId = body(review(secondOrderId, customer, 2, "Needs improvement")
                .andExpect(status().isCreated())).path("review").path("id").asString();
        call(HttpMethod.POST, "/admin/reviews/" + rejectedReviewId + "/actions", admin,
                Map.of("action", "REJECT", "reason", "Contains unverified allegations"))
                .andExpect(status().isNoContent());
        call(HttpMethod.GET, "/my/orders/" + secondOrderId + "/review", customer, null)
                .andExpect(jsonPath("$.review.status").value("REJECTED"))
                .andExpect(jsonPath("$.review.moderationReason").value("Contains unverified allegations"));
        call(HttpMethod.GET, "/businesses/" + businessId, null, null)
                .andExpect(jsonPath("$.reviews.reviewCount").value(1))
                .andExpect(jsonPath("$.reviews.reviews[0].comment").value("Tasty and quick"));
    }
}
