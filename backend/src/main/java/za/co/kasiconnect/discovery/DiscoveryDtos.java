package za.co.kasiconnect.discovery;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import za.co.kasiconnect.reviews.ReviewDtos.ReviewStats;
import za.co.kasiconnect.promotions.PromotionDtos.PromotionView;

public final class DiscoveryDtos {

    private DiscoveryDtos() {
    }

    public record Card(UUID id, String name, String categories, String suburb, Double distanceMetres,
            boolean openNow, boolean offersDelivery, boolean offersCollection, boolean phoneVerified,
            boolean identityVerified, UUID photoId, Double latitude, Double longitude,
            boolean distanceApproximate, String activePromotionTitle, int activePromotionCount) {
    }

    public record Item(UUID id, String type, String name, String description, BigDecimal price, String currency,
            boolean available) {
    }

    public record Hours(int day, LocalTime opens, LocalTime closes) {
    }

    /** Built from public fields only: there is deliberately no street address or exact position here. */
    public record Profile(Card summary, String description, String phone, String whatsapp, String landmark,
            boolean homeBased, List<Item> items, List<Hours> hours, List<UUID> photoIds, ReviewStats reviews,
            List<PromotionView> promotions) {
    }

    public record Criteria(String query, UUID categoryId, Double latitude, Double longitude, Double radiusKm,
            boolean openNow, boolean delivery, boolean collection, String suburb, String sort) {
    }

    public record ReportRequest(
            @jakarta.validation.constraints.NotNull Reason reason,
            @jakarta.validation.constraints.Size(max = 500) String details) {

        public enum Reason {
            WRONG_DETAILS, CLOSED, OFFENSIVE, SCAM, NOT_MY_BUSINESS, OTHER
        }
    }
}
