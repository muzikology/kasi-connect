package za.co.kasiconnect;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

import tools.jackson.databind.JsonNode;

import za.co.kasiconnect.discovery.DiscoveryDtos;
import za.co.kasiconnect.discovery.DiscoveryRepository;
import za.co.kasiconnect.identity.MfaService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ListingFlowTest extends ApiTestSupport {

    private static final double EXACT_LAT = -26.24811;
    private static final double EXACT_LNG = 27.85433;

    @Autowired
    DiscoveryRepository discovery;

    @Autowired
    MfaService mfa;

    /** Grants the role directly, then passes the second factor through the API. */
    private Session admin() throws Exception {
        String phone = newPhone();
        signIn(phone);
        jdbc.update("INSERT INTO user_roles SELECT id, 'ADMIN' FROM users WHERE phone = ?", phone);
        Session first = signIn(phone);
        call(HttpMethod.GET, "/admin/reports", first, null).andExpect(status().isForbidden());

        String secret = body(call(HttpMethod.POST, "/admin/mfa/setup", first, null)).path("secret").asString();
        JsonNode tokens = body(call(HttpMethod.POST, "/admin/mfa/verify", first,
                Map.of("code", Authenticator.code(secret))));
        return new Session(phone, tokens.path("accessToken").asString(), tokens.path("refreshToken").asString());
    }

    private UUID category(String slug) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE slug = ?", UUID.class, slug);
    }

    private Map<String, Object> listing(String name, boolean homeBased) {
        return Map.of("name", name, "categoryIds", List.of(category("kota")), "homeBased", homeBased,
                "offersDelivery", true, "offersCollection", true, "phone", "0825550100",
                "location", Map.of("latitude", EXACT_LAT, "longitude", EXACT_LNG, "suburb", "Soweto",
                        "landmark", "Blue gate near the taxi rank", "streetAddress", "12 Secret Street"));
    }

    private String create(Session owner, String name, boolean homeBased) throws Exception {
        return body(call(HttpMethod.POST, "/my/businesses", owner, listing(name, homeBased))
                .andExpect(status().isCreated())).path("id").asString();
    }

    private void addItem(Session owner, String id, String name) throws Exception {
        call(HttpMethod.POST, "/my/businesses/" + id + "/items", owner,
                Map.of("type", "PRODUCT", "name", name, "price", 35.50, "available", true))
                .andExpect(status().isOk());
    }

    private String published(Session owner, Session admin, String name, String item, boolean homeBased)
            throws Exception {
        String id = create(owner, name, homeBased);
        addItem(owner, id, item);
        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", owner, null).andExpect(status().isOk());
        decide(admin, id, "APPROVE").andExpect(jsonPath("$.status").value("PUBLISHED"));
        return id;
    }

    private org.springframework.test.web.servlet.ResultActions decide(Session admin, String id, String action)
            throws Exception {
        long version = body(call(HttpMethod.GET, "/admin/businesses/" + id, admin, null)).path("version").asLong();
        return call(HttpMethod.POST, "/admin/businesses/" + id + "/actions/" + action, admin,
                Map.of("reason", "Checked by a moderator", "version", version));
    }

    @Test
    void approvalFailsIfTheOwnerChangedTheListingAfterItWasViewed() throws Exception {
        Session owner = signIn(newPhone());
        Session admin = admin();
        String id = create(owner, "Changing Spaza", false);
        addItem(owner, id, "Bread");
        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", owner, null).andExpect(status().isOk());
        long seen = body(call(HttpMethod.GET, "/admin/businesses/" + id, admin, null)).path("version").asLong();

        addItem(owner, id, "Something else");

        call(HttpMethod.POST, "/admin/businesses/" + id + "/actions/APPROVE", admin,
                Map.of("reason", "Looks fine", "version", seen))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LISTING_CHANGED"));
    }

    @Test
    void anotherListingsItemCannotBeTakenOver() throws Exception {
        Session victim = signIn(newPhone());
        String theirs = create(victim, "Victim Bakery", false);
        addItem(victim, theirs, "Cake");
        String itemId = jdbc.queryForObject("SELECT id::text FROM catalogue_items WHERE business_id = ?::uuid",
                String.class, theirs);
        Session attacker = signIn(newPhone());
        String mine = create(attacker, "Other Shop", false);

        call(HttpMethod.POST, "/my/businesses/" + mine + "/items", attacker,
                Map.of("id", itemId, "type", "PRODUCT", "name", "Hijacked", "available", true))
                .andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("SELECT name || ' ' || business_id FROM catalogue_items WHERE id = ?::uuid",
                String.class, itemId)).isEqualTo("Cake " + theirs);
    }

    @Test
    void usersCanSaveOnlyPublishedBusinessesAndManageTheirOwnFavourites() throws Exception {
        Session moderator = admin();
        Session owner = signIn(newPhone());
        String liveBusiness = published(owner, moderator, "Saved Kitchen", "Kota", false);
        String draftBusiness = create(owner, "Draft Kitchen", false);
        Session customer = signIn(newPhone());
        Session otherCustomer = signIn(newPhone());

        call(HttpMethod.PUT, "/my/favourites/" + liveBusiness, customer, null)
                .andExpect(status().isNoContent());
        call(HttpMethod.PUT, "/my/favourites/" + liveBusiness, customer, null)
                .andExpect(status().isNoContent());
        JsonNode favourites = body(call(HttpMethod.GET, "/my/favourites", customer, null));
        assertThat(favourites.size()).isEqualTo(1);
        assertThat(favourites.get(0).path("name").asString()).isEqualTo("Saved Kitchen");
        assertThat(body(call(HttpMethod.GET, "/my/favourites/" + liveBusiness, customer, null)).asBoolean())
                .isTrue();
        assertThat(body(call(HttpMethod.GET, "/my/favourites", otherCustomer, null)).size()).isZero();
        assertThat(body(call(HttpMethod.GET, "/my/favourites/" + liveBusiness, otherCustomer, null)).asBoolean())
                .isFalse();
        call(HttpMethod.DELETE, "/my/favourites/" + liveBusiness, otherCustomer, null)
                .andExpect(status().isNoContent());
        assertThat(body(call(HttpMethod.GET, "/my/favourites/" + liveBusiness, customer, null)).asBoolean())
                .isTrue();

        JsonNode export = body(call(HttpMethod.GET, "/me/export", customer, null));
        assertThat(export.path("favourites").size()).isEqualTo(1);
        assertThat(export.path("favourites").get(0).path("businessId").asString()).isEqualTo(liveBusiness);

        call(HttpMethod.PUT, "/my/favourites/" + draftBusiness, customer, null)
                .andExpect(status().isNotFound());
        assertThat(body(call(HttpMethod.GET, "/my/favourites/" + draftBusiness, customer, null)).asBoolean())
                .isFalse();

        call(HttpMethod.DELETE, "/my/favourites/" + liveBusiness, customer, null)
                .andExpect(status().isNoContent());
        call(HttpMethod.DELETE, "/my/favourites/" + liveBusiness, customer, null)
                .andExpect(status().isNoContent());
        assertThat(body(call(HttpMethod.GET, "/my/favourites", customer, null)).size()).isZero();
        assertThat(body(call(HttpMethod.GET, "/my/favourites/" + liveBusiness, customer, null)).asBoolean())
                .isFalse();
    }

    @Test
    void customerEnquiriesReachTheBusinessAndCanBeHandledSafely() throws Exception {
        Session moderator = admin();
        Session owner = signIn(newPhone());
        String businessId = published(owner, moderator, "Enquiry Kitchen", "Kota", false);
        Session customer = signIn(newPhone());
        Session otherCustomer = signIn(newPhone());

        JsonNode created = body(call(HttpMethod.POST, "/my/enquiries", customer,
                Map.of("businessId", businessId, "message", "Do you have vegetarian options?"))
                .andExpect(status().isCreated()));
        String enquiryId = created.path("id").asString();
        assertThat(created.path("status").asString()).isEqualTo("OPEN");
        assertThat(created.path("customerPhone").isNull()).isTrue();

        JsonNode merchantEnquiries = body(call(HttpMethod.GET, "/my/business-enquiries", owner, null));
        assertThat(merchantEnquiries.size()).isEqualTo(1);
        assertThat(merchantEnquiries.get(0).path("message").asString())
                .isEqualTo("Do you have vegetarian options?");
        assertThat(merchantEnquiries.get(0).path("customerPhone").asString()).isEqualTo(customer.phone());
        call(HttpMethod.GET, "/my/business-enquiries/" + enquiryId, otherCustomer, null)
                .andExpect(status().isNotFound());
        call(HttpMethod.GET, "/my/enquiries/" + enquiryId, otherCustomer, null)
                .andExpect(status().isNotFound());

        JsonNode merchantInbox = body(call(HttpMethod.GET, "/my/notifications", owner, null));
        assertThat(merchantInbox.path("notifications").get(0).path("type").asString())
                .isEqualTo("ENQUIRY_SUBMITTED");
        assertThat(merchantInbox.path("notifications").get(0).path("enquiryId").asString())
                .isEqualTo(enquiryId);

        call(HttpMethod.POST, "/my/business-enquiries/" + enquiryId + "/handled", owner, null)
                .andExpect(jsonPath("$.status").value("HANDLED"));
        call(HttpMethod.POST, "/my/business-enquiries/" + enquiryId + "/handled", owner, null)
                .andExpect(jsonPath("$.status").value("HANDLED"));
        JsonNode customerEnquiries = body(call(HttpMethod.GET, "/my/enquiries", customer, null));
        assertThat(customerEnquiries.get(0).path("status").asString()).isEqualTo("HANDLED");
        assertThat(customerEnquiries.get(0).path("customerPhone").isNull()).isTrue();

        JsonNode export = body(call(HttpMethod.GET, "/me/export", customer, null));
        assertThat(export.path("enquiries").size()).isEqualTo(1);
        assertThat(export.path("enquiries").get(0).path("message").asString())
                .isEqualTo("Do you have vegetarian options?");
    }

    @Test
    void becomingHomeBasedHidesThePointEvenWhenNoLocationIsSent() throws Exception {
        Session owner = signIn(newPhone());
        String id = create(owner, "Moving Home", false);
        var request = new java.util.HashMap<>(listing("Moving Home", true));
        request.remove("location");

        call(HttpMethod.PUT, "/my/businesses/" + id, owner, request).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT public_latitude FROM business_locations WHERE business_id = ?::uuid",
                Double.class, id)).isNotEqualTo(EXACT_LAT);
    }

    @Test
    void draftIsSubmittedReviewedPublishedAndModerated() throws Exception {
        Session owner = signIn(newPhone());
        Session admin = admin();
        String id = create(owner, "Mama Joy Kitchen", false);

        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", owner, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("LISTING_INCOMPLETE"));
        call(HttpMethod.GET, "/businesses/" + id, null, null).andExpect(status().isNotFound());
        call(HttpMethod.GET, "/my/businesses/" + id, signIn(newPhone()), null).andExpect(status().isNotFound());

        addItem(owner, id, "Quarter kota special");
        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", owner, null)
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
        decide(admin, id, "REJECT").andExpect(jsonPath("$.statusReason").value("Checked by a moderator"));
        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", owner, null).andExpect(status().isOk());
        decide(admin, id, "APPROVE").andExpect(status().isOk());

        // A product keyword finds the business that sells it.
        call(HttpMethod.GET, "/search/businesses?q=quarter kota", null, null)
                .andExpect(jsonPath("$.items[0].id").value(id));
        call(HttpMethod.GET, "/search/businesses?q=Quater Kota", null, null)
                .andExpect(jsonPath("$.items[0].id").value(id));

        // Name changes on a live listing wait for review while the old name stays public.
        var renamed = new java.util.HashMap<>(listing("Mama Joy Eatery", false));
        call(HttpMethod.PUT, "/my/businesses/" + id, owner, renamed)
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.pendingName").value("Mama Joy Eatery"));
        call(HttpMethod.GET, "/businesses/" + id, null, null)
                .andExpect(jsonPath("$.summary.name").value("Mama Joy Kitchen"));
        call(HttpMethod.GET, "/admin/businesses", admin, null)
                .andExpect(jsonPath("$.items[?(@.id=='" + id + "')]").isNotEmpty());
        decide(admin, id, "APPROVE_CHANGES").andExpect(jsonPath("$.name").value("Mama Joy Eatery"));

        call(HttpMethod.POST, "/businesses/" + id + "/reports", null, Map.of("reason", "CLOSED"))
                .andExpect(status().isAccepted());
        String report = body(call(HttpMethod.GET, "/admin/reports?size=50", admin, null))
                .path("items").valueStream()
                .filter(node -> node.path("businessId").asString().equals(id))
                .findFirst().orElseThrow().path("id").asString();
        call(HttpMethod.POST, "/admin/reports/" + report + "/resolve", admin,
                Map.of("upheld", true, "note", "Confirmed closed")).andExpect(status().isNoContent());

        decide(admin, id, "SUSPEND").andExpect(jsonPath("$.status").value("SUSPENDED"));
        call(HttpMethod.GET, "/businesses/" + id, null, null).andExpect(status().isNotFound());
        decide(admin, id, "REINSTATE").andExpect(jsonPath("$.status").value("PUBLISHED"));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE target_id = ?::uuid AND actor_id IS NOT NULL "
                        + "AND reason IS NOT NULL", Long.class, id)).isEqualTo(5);
    }

    @Test
    void homeBasedListingsNeverRevealTheExactPlace() throws Exception {
        Session owner = signIn(newPhone());
        String id = published(owner, admin(), "Gogo Bakes", "Vetkoek", true);

        String profile = call(HttpMethod.GET, "/businesses/" + id + "?lat=" + EXACT_LAT + "&lng=" + EXACT_LNG,
                null, null).andReturn().getResponse().getContentAsString();
        assertThat(profile)
                .doesNotContain("Secret Street", "Blue gate", String.valueOf(EXACT_LAT), String.valueOf(EXACT_LNG));
        var summary = json.readTree(profile).path("summary");
        assertThat(summary.path("distanceApproximate").asBoolean()).isTrue();
        assertThat(summary.path("distanceMetres").asDouble()).isPositive();
        assertThat(summary.path("distanceMetres").asDouble() % 500).isZero();
    }

    @Test
    void nearbySearchSortsByDistanceAndOpenNowHandlesOvernightHours() throws Exception {
        Session owner = signIn(newPhone());
        String id = published(owner, admin(), "Midnight Shisanyama", "Braai platter zulu", false);
        call(HttpMethod.PUT, "/my/businesses/" + id + "/hours", owner,
                Map.of("hours", List.of(Map.of("day", 5, "opens", "18:00", "closes", "02:00"))))
                .andExpect(status().isOk());

        call(HttpMethod.GET, "/search/businesses?q=platter zulu&lat=-26.25&lng=27.85&radiusKm=5", null, null)
                .andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.items[0].distanceMetres").isNumber());
        call(HttpMethod.GET, "/search/businesses?q=platter zulu&lat=-25.7&lng=28.2&radiusKm=5", null, null)
                .andExpect(jsonPath("$.totalElements").value(0));

        // 2026-12-25 is a Friday.
        assertThat(openAt("2026-12-25T23:00", "platter zulu")).containsExactly(true);
        assertThat(openAt("2026-12-26T01:30", "platter zulu")).containsExactly(true);
        assertThat(openAt("2026-12-26T02:00", "platter zulu")).containsExactly(false);
        assertThat(openAt("2026-12-25T12:00", "platter zulu")).containsExactly(false);
    }

    private List<Boolean> openAt(String when, String query) {
        var criteria = new DiscoveryDtos.Criteria(query, null, null, null, null, false, false, false, null, null);
        return discovery.search(criteria, LocalDateTime.parse(when), 10, 0).cards().stream()
                .map(DiscoveryDtos.Card::openNow)
                .toList();
    }

    @Test
    void photosAreStrippedOfMetadataAndPrivateUntilPublished() throws Exception {
        Session owner = signIn(newPhone());
        String id = create(owner, "Photo Spaza", false);

        var upload = new MockMultipartFile("file", "a.jpg", "image/jpeg", Images.sidewaysJpegWithMetadata());
        JsonNode updated = json.readTree(mvc.perform(multipart("/api/v1/my/businesses/" + id + "/photos")
                .file(upload)
                .header("Authorization", "Bearer " + owner.access()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String photo = updated.path("photos").get(0).path("id").asString();

        call(HttpMethod.GET, "/photos/" + photo, null, null).andExpect(status().isNotFound());
        byte[] stored = call(HttpMethod.GET, "/photos/" + photo, owner, null)
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("Exif");
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(stored));
        assertThat(image.getWidth()).isLessThan(image.getHeight());

        mvc.perform(multipart("/api/v1/my/businesses/" + id + "/photos")
                .file(new MockMultipartFile("file", "a.txt", "image/jpeg", "not an image".getBytes()))
                .header("Authorization", "Bearer " + owner.access()))
                .andExpect(jsonPath("$.code").value("INVALID_IMAGE"));
    }

    @Test
    void agentDraftsAreClaimedAndSubmittedOnlyByTheOwner() throws Exception {
        Session admin = admin();
        String agentPhone = newPhone();
        signIn(agentPhone);
        call(HttpMethod.POST, "/admin/users/agent", admin,
                Map.of("phone", agentPhone, "granted", true, "reason", "Pilot agent"))
                .andExpect(status().isNoContent());
        Session agent = signIn(agentPhone);
        String ownerPhone = newPhone();

        String id = body(call(HttpMethod.POST, "/agent/businesses", agent,
                Map.of("ownerPhone", ownerPhone, "business", listing("Agent Assisted Salon", false))))
                .path("id").asString();
        addItem(agent, id, "Braids");
        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", agent, null)
                .andExpect(jsonPath("$.code").value("OWNER_MUST_SUBMIT"));

        Session owner = signIn(ownerPhone);
        call(HttpMethod.GET, "/my/businesses", owner, null)
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].agentAssisted").value(true));
        call(HttpMethod.POST, "/my/businesses/" + id + "/submit", owner, null)
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
    }

    @Test
    void retryingACreateDoesNotDuplicate() throws Exception {
        Session owner = signIn(newPhone());
        var request = new java.util.HashMap<>(listing("Retry Car Wash", false));
        request.put("id", UUID.randomUUID().toString());

        call(HttpMethod.POST, "/my/businesses", owner, request).andExpect(status().isCreated());
        call(HttpMethod.POST, "/my/businesses", owner, request).andExpect(status().isCreated());

        call(HttpMethod.GET, "/my/businesses", owner, null).andExpect(jsonPath("$.length()").value(1));
    }

    private static final class Images {

        static byte[] sidewaysJpegWithMetadata() throws Exception {
            var out = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB), "jpeg", out);
            byte[] jpeg = out.toByteArray();
            // Little-endian TIFF with one entry: orientation 6 (rotate a quarter turn).
            byte[] exif = { (byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0, 'I', 'I', 42, 0, 8, 0, 0, 0,
                    1, 0, 0x12, 1, 3, 0, 1, 0, 0, 0, 6, 0, 0, 0, 0, 0, 0, 0 };
            var withExif = new ByteArrayOutputStream();
            withExif.write(jpeg, 0, 2);
            withExif.write(exif);
            withExif.write(jpeg, 2, jpeg.length - 2);
            return withExif.toByteArray();
        }
    }
}
