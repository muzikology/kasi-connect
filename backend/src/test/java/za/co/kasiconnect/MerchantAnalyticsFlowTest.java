package za.co.kasiconnect;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import tools.jackson.databind.JsonNode;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MerchantAnalyticsFlowTest extends ApiTestSupport {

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

    private String publishedBusiness(Session owner, Session admin) throws Exception {
        UUID categoryId = jdbc.queryForObject("SELECT id FROM categories WHERE slug = 'kota'", UUID.class);
        JsonNode business = body(call(HttpMethod.POST, "/my/businesses", owner, Map.of(
                "name", "Analytics Kitchen",
                "categoryIds", List.of(categoryId),
                "homeBased", false,
                "offersDelivery", true,
                "offersCollection", true,
                "phone", "0825550100",
                "location", Map.of(
                        "latitude", -26.24811,
                        "longitude", 27.85433,
                        "suburb", "Soweto",
                        "landmark", "Near the taxi rank"))).andExpect(status().isCreated()));
        String id = business.path("id").asString();
        call(HttpMethod.POST, "/my/businesses/" + id + "/items", owner,
                Map.of("type", "PRODUCT", "name", "Kota", "price", 35.50, "available", true))
                .andExpect(status().isOk());
        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", owner, null)
                .andExpect(status().isOk());
        long version = body(call(HttpMethod.GET, "/admin/businesses/" + id, admin, null))
                .path("version").asLong();
        call(HttpMethod.POST, "/admin/businesses/" + id + "/actions/APPROVE", admin,
                Map.of("reason", "Checked by a moderator", "version", version))
                .andExpect(status().isOk());
        return id;
    }

    private UUID userId(Session session) {
        return jdbc.queryForObject("SELECT id FROM users WHERE phone = ?", UUID.class, session.phone());
    }

    private UUID insertOrder(UUID businessId, UUID customerId, String status, Instant createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO orders
                    (id, customer_id, business_id, business_name, request_hash, status, fulfillment,
                     expires_at, created_at, updated_at)
                VALUES (?::uuid, ?::uuid, ?::uuid, 'Analytics Kitchen', ?, ?, 'COLLECTION', ?, ?, ?)
                """,
                id, customerId, businessId, UUID.randomUUID().toString(), status,
                Timestamp.from(Instant.now().plus(Duration.ofMinutes(15))),
                Timestamp.from(createdAt), Timestamp.from(createdAt));
        return id;
    }

    private void insertEnquiry(UUID businessId, UUID customerId, String status, Instant createdAt) {
        jdbc.update("""
                INSERT INTO enquiries (id, customer_id, business_id, business_name, message, status, created_at)
                VALUES (?::uuid, ?::uuid, ?::uuid, 'Analytics Kitchen', 'Private test message', ?, ?)
                """,
                UUID.randomUUID(), customerId, businessId, status, Timestamp.from(createdAt));
    }

    private void insertApprovedReview(UUID businessId, UUID customerId, UUID moderatorId, int rating,
            Instant createdAt) {
        UUID orderId = insertOrder(businessId, customerId, "COMPLETED", createdAt);
        jdbc.update("""
                INSERT INTO reviews
                    (id, order_id, customer_id, business_id, rating, status, moderation_reason,
                     moderated_by, moderated_at, created_at)
                VALUES (?::uuid, ?::uuid, ?::uuid, ?::uuid, ?, 'APPROVED',
                        'Approved in test', ?::uuid, ?, ?)
                """,
                UUID.randomUUID(), orderId, customerId, businessId, rating,
                moderatorId, Timestamp.from(Instant.now()), Timestamp.from(createdAt));
    }

    @Test
    void ownerSeesPrivacySafeAggregatesForSelectedWindow() throws Exception {
        Session moderator = admin();
        Session owner = signIn(newPhone());
        Session customer = signIn(newPhone());
        Session anotherOwner = signIn(newPhone());
        String businessId = publishedBusiness(owner, moderator);
        UUID business = UUID.fromString(businessId);
        UUID customerId = userId(customer);
        UUID moderatorId = userId(moderator);
        Instant now = Instant.now();

        insertOrder(business, customerId, "SUBMITTED", now.minus(Duration.ofDays(7)).plusSeconds(10));
        insertOrder(business, customerId, "ACCEPTED", now.minus(Duration.ofDays(2)));
        insertOrder(business, customerId, "READY", now.minus(Duration.ofDays(8)));
        insertEnquiry(business, customerId, "OPEN", now.minus(Duration.ofDays(1)));
        insertEnquiry(business, customerId, "HANDLED", now.minus(Duration.ofDays(5)));
        insertEnquiry(business, customerId, "HANDLED", now.minus(Duration.ofDays(8)));
        jdbc.update("INSERT INTO favourites (user_id, business_id, created_at) VALUES (?::uuid, ?::uuid, ?)",
                customerId, business, Timestamp.from(now));
        insertApprovedReview(business, customerId, moderatorId, 5, now.minus(Duration.ofDays(100)));
        insertApprovedReview(business, customerId, moderatorId, 3, now.minus(Duration.ofDays(95)));

        call(HttpMethod.GET, "/my/businesses/" + businessId + "/analytics?periodDays=7", owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enquiryTotal").value(2))
                .andExpect(jsonPath("$.enquiryOpen").value(1))
                .andExpect(jsonPath("$.enquiryHandled").value(1))
                .andExpect(jsonPath("$.orders.submitted").value(1))
                .andExpect(jsonPath("$.orders.accepted").value(1))
                .andExpect(jsonPath("$.orders.ready").value(0))
                .andExpect(jsonPath("$.totalSavedFavourites").value(1))
                .andExpect(jsonPath("$.allTimeApprovedReviewAverage").value(4.0))
                .andExpect(jsonPath("$.allTimeApprovedReviewCount").value(2))
                .andExpect(jsonPath("$.customerPhone").doesNotExist())
                .andExpect(jsonPath("$.enquiryMessages").doesNotExist());
        call(HttpMethod.GET, "/my/businesses/" + businessId + "/analytics?periodDays=90", owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enquiryTotal").value(3))
                .andExpect(jsonPath("$.enquiryHandled").value(2))
                .andExpect(jsonPath("$.orders.ready").value(1));
        call(HttpMethod.GET, "/my/businesses/" + businessId + "/analytics?periodDays=14", owner, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ANALYTICS_PERIOD"));
        call(HttpMethod.GET, "/my/businesses/" + businessId + "/analytics", anotherOwner, null)
                .andExpect(status().isNotFound());
    }
}
