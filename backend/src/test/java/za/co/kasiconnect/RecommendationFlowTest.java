package za.co.kasiconnect;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;

import za.co.kasiconnect.identity.MfaService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RecommendationFlowTest extends ApiTestSupport {

    @Autowired
    MfaService mfa;

    private UUID category(String slug) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE slug = ?", UUID.class, slug);
    }

    private Session admin() throws Exception {
        String phone = newPhone();
        signIn(phone);
        jdbc.update("INSERT INTO user_roles SELECT id, 'ADMIN' FROM users WHERE phone = ?", phone);
        Session first = signIn(phone);
        call(HttpMethod.GET, "/admin/recommendations", first, null)
                .andExpect(status().isForbidden());

        String secret = body(call(HttpMethod.POST, "/admin/mfa/setup", first, null))
                .path("secret").asString();
        JsonNode tokens = body(call(HttpMethod.POST, "/admin/mfa/verify", first,
                Map.of("code", Authenticator.code(secret))));
        Session verified = new Session(phone, tokens.path("accessToken").asString(),
                tokens.path("refreshToken").asString());
        call(HttpMethod.GET, "/admin/recommendations?page=0&size=20", verified, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
        return verified;
    }

    private org.springframework.test.web.servlet.ResultActions submit(
            Session user, Map<String, Object> request) throws Exception {
        MockMultipartFile part = new MockMultipartFile(
                "request", "recommendation.json", MediaType.APPLICATION_JSON_VALUE,
                json.writeValueAsBytes(request));
        MockMultipartHttpServletRequestBuilder builder = multipart("/api/v1/my/recommendations")
                .file(part);
        if (user != null) {
            builder.header("Authorization", "Bearer " + user.access());
        }
        return mvc.perform(builder);
    }

    private Map<String, Object> recommendation(String id, String name, String phone, boolean permission,
            boolean confirmDuplicates) {
        return Map.of(
                "id", id,
                "name", name,
                "categoryId", category("kota"),
                "suburb", "Soweto",
                "contactPhone", phone == null ? "" : phone,
                "contactPermissionGranted", permission,
                "confirmPotentialDuplicates", confirmDuplicates);
    }

    private void decideListing(Session admin, String id) throws Exception {
        long version = body(call(HttpMethod.GET, "/admin/businesses/" + id, admin, null))
                .path("version").asLong();
        call(HttpMethod.POST, "/admin/businesses/" + id + "/actions/APPROVE", admin,
                Map.of("reason", "Owner confirmed and listing reviewed", "version", version))
                .andExpect(status().isOk());
    }

    @Test
    void recommendationNeedsExplicitOwnerClaimAndNeverGrantsSubmitterManagement() throws Exception {
        Session recommender = signIn(newPhone());
        String ownerPhone = newPhone();
        String recommendationId = UUID.randomUUID().toString();
        submit(recommender, recommendation(recommendationId, "Soweto Kitchen", ownerPhone, true, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        assertThat(body(call(HttpMethod.GET, "/my/recommendations", recommender, null)).size()).isEqualTo(1);
        JsonNode submittedExport = body(call(HttpMethod.GET, "/me/export", recommender, null));
        assertThat(submittedExport.path("recommendations").get(0).path("contactPhone").asString())
                .isEqualTo(ownerPhone);

        Session anotherUser = signIn(newPhone());
        assertThat(body(call(HttpMethod.GET, "/my/recommendations", anotherUser, null)).size()).isZero();
        submit(recommender, recommendation(UUID.randomUUID().toString(), "Soweto Kitchen", ownerPhone, true, false))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RECOMMENDATION"));

        Session moderator = admin();
        call(HttpMethod.POST, "/admin/recommendations/" + recommendationId + "/review", moderator,
                Map.of("reason", "Check the submitted details"))
                .andExpect(status().isNoContent());
        call(HttpMethod.POST, "/admin/recommendations/" + recommendationId + "/invite", moderator,
                Map.of("reason", "The recommender gave permission to contact this number"))
                .andExpect(status().isNoContent());
        String invitationCode = INVITATION_CODES.get(ownerPhone);
        assertThat(invitationCode).isNotBlank();

        call(HttpMethod.POST, "/my/recommendations/claim", recommender,
                Map.of("invitationCode", invitationCode))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVITATION_INVALID"));

        Session owner = signIn(ownerPhone);
        JsonNode result = body(call(HttpMethod.POST, "/my/recommendations/claim", owner,
                Map.of("invitationCode", invitationCode)).andExpect(status().isOk()));
        String businessId = result.path("businessId").asString();
        assertThat(businessId).isNotBlank();
        String recommenderId = jdbc.queryForObject("SELECT id::text FROM users WHERE phone = ?",
                String.class, recommender.phone());
        assertThat(jdbc.queryForObject("SELECT owner_id::text FROM businesses WHERE id = ?::uuid",
                String.class, businessId)).isNotEqualTo(recommenderId);
        call(HttpMethod.GET, "/my/businesses/" + businessId, recommender, null)
                .andExpect(status().isNotFound());

        call(HttpMethod.PUT, "/my/businesses/" + businessId, owner,
                Map.of("name", "Soweto Kitchen", "description", "A neighbourhood favourite.",
                        "phone", ownerPhone, "categoryIds", List.of(category("kota")),
                        "offersDelivery", false, "offersCollection", true, "homeBased", false,
                        "location", Map.of("suburb", "Soweto")))
                .andExpect(status().isOk());
        call(HttpMethod.POST, "/my/businesses/" + businessId + "/items", owner,
                Map.of("type", "PRODUCT", "name", "Kota", "available", true))
                .andExpect(status().isOk());
        call(HttpMethod.POST, "/my/businesses/" + businessId + "/submit", owner, null)
                .andExpect(status().isOk());
        decideListing(moderator, businessId);
        JsonNode recommendations = body(call(HttpMethod.GET, "/my/recommendations", recommender, null));
        assertThat(recommendations.get(0).path("status").asString()).isEqualTo("PUBLISHED");
        JsonNode export = body(call(HttpMethod.GET, "/me/export", recommender, null));
        assertThat(export.path("recommendations").get(0).path("contactPhone").asString())
                .isEmpty();

        call(HttpMethod.POST, "/my/recommendations/claim", owner,
                Map.of("invitationCode", invitationCode))
                .andExpect(status().isBadRequest());
    }

    @Test
    void contactPermissionAndPotentialDuplicatesAreValidatedBeforeSubmission() throws Exception {
        Session user = signIn(newPhone());
        submit(user, recommendation(UUID.randomUUID().toString(), "Neighbourhood Kota", newPhone(), false, false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CONTACT_PERMISSION_REQUIRED"));

        Session moderator = admin();
        String ownerPhone = newPhone();
        String firstId = UUID.randomUUID().toString();
        submit(user, recommendation(firstId, "Popular Kota", null, false, false))
                .andExpect(status().isCreated());

        call(HttpMethod.POST, "/admin/recommendations/" + firstId + "/review", moderator,
                Map.of("reason", "Review the recommendation"))
                .andExpect(status().isNoContent());
        call(HttpMethod.POST, "/admin/recommendations/" + firstId + "/reject", moderator,
                Map.of("reason", "Closed for this duplicate test"))
                .andExpect(status().isNoContent());

        Session owner = signIn(ownerPhone);
        String businessId = body(call(HttpMethod.POST, "/my/businesses", owner,
                Map.of("name", "Popular Kota", "categoryIds", List.of(category("kota")),
                        "phone", ownerPhone, "offersDelivery", false, "offersCollection", true,
                        "homeBased", false, "location", Map.of("suburb", "Soweto"))))
                .path("id").asString();
        call(HttpMethod.POST, "/my/businesses/" + businessId + "/items", owner,
                Map.of("type", "PRODUCT", "name", "Kota", "available", true))
                .andExpect(status().isOk());
        call(HttpMethod.POST, "/my/businesses/" + businessId + "/submit", owner, null)
                .andExpect(status().isOk());
        decideListing(moderator, businessId);

        call(HttpMethod.GET, "/my/recommendations/duplicates?name=Popular%20Kota&suburb=Soweto", user, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Popular Kota"));
        submit(user, recommendation(UUID.randomUUID().toString(), "Popular Kota", null, false, false))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("POTENTIAL_DUPLICATE"));
        submit(user, recommendation(UUID.randomUUID().toString(), "Popular Kota", null, false, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        assertThat(jdbc.queryForObject("SELECT possible_duplicate FROM community_recommendations "
                + "WHERE name = 'Popular Kota' AND submitter_id = "
                + "(SELECT id FROM users WHERE phone = ?) AND status <> 'REJECTED'",
                Boolean.class, user.phone())).isTrue();
    }
}
