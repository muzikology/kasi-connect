package za.co.kasiconnect;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import tools.jackson.databind.JsonNode;

import za.co.kasiconnect.discovery.DiscoveryRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PromotionFlowTest extends ApiTestSupport {

    @Autowired
    DiscoveryRepository discovery;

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
                "name", "Promotion Test Shop",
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

    private Map<String, Object> promotion(String title, Instant endsAt) {
        return Map.of("title", title, "description", "A limited-time offer",
                "endsAt", endsAt.toString());
    }

    @Test
    void promotionOwnershipLimitsAndPublicVisibilityAreEnforced() throws Exception {
        Session moderator = admin();
        Session owner = signIn(newPhone());
        Session anotherOwner = signIn(newPhone());
        String businessId = publishedBusiness(owner, moderator);

        JsonNode first = body(call(HttpMethod.POST, "/my/businesses/" + businessId + "/promotions", owner,
                promotion("Lunch special", Instant.now().plus(Duration.ofDays(10))))
                .andExpect(status().isCreated()));
        JsonNode second = body(call(HttpMethod.POST, "/my/businesses/" + businessId + "/promotions", owner,
                promotion("Family deal", Instant.now().plus(Duration.ofDays(11))))
                .andExpect(status().isCreated()));
        call(HttpMethod.POST, "/my/businesses/" + businessId + "/promotions", owner,
                promotion("Weekend offer", Instant.now().plus(Duration.ofDays(12))))
                .andExpect(status().isCreated());

        call(HttpMethod.POST, "/my/businesses/" + businessId + "/promotions", owner,
                promotion("Fourth offer", Instant.now().plus(Duration.ofDays(13))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROMOTION_LIMIT_REACHED"));
        call(HttpMethod.POST, "/my/businesses/" + businessId + "/promotions", owner,
                promotion("Too long", Instant.now().plus(Duration.ofDays(31))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROMOTION_TOO_LONG"));
        call(HttpMethod.GET, "/my/businesses/" + businessId + "/promotions", anotherOwner, null)
                .andExpect(status().isNotFound());
        call(HttpMethod.PUT, "/my/businesses/" + businessId + "/promotions/"
                + first.path("id").asString(), owner,
                promotion("Updated lunch special", Instant.now().plus(Duration.ofDays(9))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated lunch special"));

        var profile = discovery.profile(UUID.fromString(businessId), null, null, LocalDateTime.now())
                .orElseThrow();
        assertThat(profile.summary().activePromotionCount()).isEqualTo(3);
        assertThat(profile.summary().activePromotionTitle()).isNotBlank();
        assertThat(profile.promotions()).hasSize(3);

        call(HttpMethod.POST, "/my/businesses/" + businessId + "/promotions/"
                + first.path("id").asString() + "/end", owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        jdbc.update("""
                UPDATE promotions SET starts_at = now() - interval '1 day',
                    ends_at = now() - interval '1 second' WHERE id = ?::uuid
                """,
                second.path("id").asString());

        profile = discovery.profile(UUID.fromString(businessId), null, null, LocalDateTime.now())
                .orElseThrow();
        assertThat(profile.summary().activePromotionCount()).isEqualTo(1);
        assertThat(profile.promotions()).hasSize(1);

        JsonNode managed = body(call(HttpMethod.GET,
                "/my/businesses/" + businessId + "/promotions", owner, null));
        assertThat(managed).hasSize(3);
        assertThat(managed.toString()).contains("\"active\":false");
    }
}
