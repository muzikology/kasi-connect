package za.co.kasiconnect.discovery;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import za.co.kasiconnect.reviews.ReviewRepository;
import za.co.kasiconnect.promotions.PromotionRepository;

/** Public reads. Every query is limited to published listings and public columns. */
@Repository
public class DiscoveryRepository {

    private static final String POINT = "ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography";

    // A period whose closing time is not after its opening time runs past midnight.
    private static final String OPEN_NOW = """
            EXISTS (SELECT 1 FROM business_hours h WHERE h.business_id = b.id AND (
                (h.day_of_week = :today AND h.opens <= :time AND (h.closes > :time OR h.closes <= h.opens))
                OR (h.day_of_week = :yesterday AND h.closes <= h.opens AND h.closes > :time)))""";

    private static final String MATCHES_TEXT = """
            (b.name ILIKE :like OR b.name % :q OR l.suburb ILIKE :like
             OR to_tsvector('simple', b.name || ' ' || coalesce(b.description, '')) @@ plainto_tsquery('simple', :q)
             OR EXISTS (SELECT 1 FROM catalogue_items i WHERE i.business_id = b.id AND i.available
                        AND (i.name ILIKE :like OR word_similarity(:q, i.name) > 0.5))
             OR EXISTS (SELECT 1 FROM business_categories bc
                        JOIN categories c ON c.id = bc.category_id
                        LEFT JOIN categories parent ON parent.id = c.parent_id
                        WHERE bc.business_id = b.id AND NOT bc.pending
                          AND (c.name ILIKE :like OR parent.name ILIKE :like)))""";

    private static final String FROM = """
            FROM businesses b
            LEFT JOIN business_locations l ON l.business_id = b.id
            WHERE b.status = 'PUBLISHED'""";

    private final JdbcClient jdbc;
    private final ReviewRepository reviews;
    private final PromotionRepository promotions;

    public DiscoveryRepository(JdbcClient jdbc, ReviewRepository reviews, PromotionRepository promotions) {
        this.jdbc = jdbc;
        this.reviews = reviews;
        this.promotions = promotions;
    }

    public record SearchResult(List<DiscoveryDtos.Card> cards, long total) {
    }

    public SearchResult search(DiscoveryDtos.Criteria criteria, LocalDateTime now, int limit, long offset) {
        Map<String, Object> params = new HashMap<>(clock(now));
        var where = new StringBuilder(FROM);
        String query = criteria.query() == null ? "" : criteria.query().strip();
        if (!query.isEmpty()) {
            where.append(" AND ").append(MATCHES_TEXT);
            params.put("q", query);
            params.put("like", "%" + query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        if (criteria.categoryId() != null) {
            where.append("""
                     AND EXISTS (SELECT 1 FROM business_categories bc JOIN categories c ON c.id = bc.category_id
                                 WHERE bc.business_id = b.id AND NOT bc.pending
                                   AND (c.id = :category OR c.parent_id = :category))""");
            params.put("category", criteria.categoryId());
        }
        if (criteria.suburb() != null && !criteria.suburb().isBlank()) {
            where.append(" AND lower(l.suburb) = lower(:suburb)");
            params.put("suburb", criteria.suburb().strip());
        }
        if (criteria.delivery()) {
            where.append(" AND b.offers_delivery");
        }
        if (criteria.collection()) {
            where.append(" AND b.offers_collection");
        }
        if (criteria.openNow()) {
            where.append(" AND ").append(OPEN_NOW);
        }
        boolean near = criteria.latitude() != null && criteria.longitude() != null;
        if (near) {
            params.put("lat", criteria.latitude());
            params.put("lng", criteria.longitude());
            if (criteria.radiusKm() != null) {
                where.append(" AND ST_DWithin(l.public_geo, ").append(POINT).append(", :radius)");
                params.put("radius", criteria.radiusKm() * 1000);
            }
        }

        long total = jdbc.sql("SELECT count(*) " + where).params(params).query(Long.class).single();

        String order = "b.published_at DESC";
        if ("name".equals(criteria.sort())) {
            order = "lower(b.name)";
        } else if (near && !"recent".equals(criteria.sort())) {
            order = "ST_Distance(l.public_geo, " + POINT + ") ASC NULLS LAST";
        } else if (!query.isEmpty() && !"recent".equals(criteria.sort())) {
            order = "similarity(b.name, :q) DESC, b.published_at DESC";
        }
        params.put("limit", limit);
        params.put("offset", offset);
        List<DiscoveryDtos.Card> cards = jdbc
                .sql(select(near) + where + " ORDER BY " + order + ", b.id LIMIT :limit OFFSET :offset")
                .params(params)
                .query((rs, row) -> card(rs))
                .list();
        return new SearchResult(cards, total);
    }

    public List<DiscoveryDtos.Card> favourites(UUID userId, LocalDateTime now) {
        Map<String, Object> params = new HashMap<>(clock(now));
        params.put("userId", userId);
        return jdbc.sql(select(false) + FROM + """
                 AND EXISTS (SELECT 1 FROM favourites f WHERE f.business_id = b.id AND f.user_id = :userId)
                 ORDER BY (SELECT f.created_at FROM favourites f
                           WHERE f.business_id = b.id AND f.user_id = :userId) DESC, b.id
                 LIMIT 100
                """)
                .params(params)
                .query((rs, row) -> card(rs))
                .list();
    }

    public Optional<DiscoveryDtos.Profile> profile(UUID id, Double latitude, Double longitude, LocalDateTime now) {
        Map<String, Object> params = new HashMap<>(clock(now));
        params.put("id", id);
        boolean near = latitude != null && longitude != null;
        if (near) {
            params.put("lat", latitude);
            params.put("lng", longitude);
        }
        return jdbc.sql(select(near)
                + ", b.description, b.phone, b.whatsapp, b.home_based, "
                + "CASE WHEN b.home_based THEN NULL ELSE l.landmark END AS public_landmark "
                + FROM + " AND b.id = :id")
                .params(params)
                .query((rs, row) -> new DiscoveryDtos.Profile(card(rs), rs.getString("description"),
                        rs.getString("phone"), rs.getString("whatsapp"), rs.getString("public_landmark"),
                        rs.getBoolean("home_based"), items(id), hours(id), photoIds(id), reviews.publicStats(id),
                        promotions.activeForBusiness(id)))
                .optional();
    }

    private List<DiscoveryDtos.Item> items(UUID businessId) {
        return jdbc.sql("SELECT * FROM catalogue_items WHERE business_id = ? ORDER BY available DESC, created_at")
                .param(businessId)
                .query((rs, row) -> new DiscoveryDtos.Item(rs.getObject("id", UUID.class), rs.getString("type"),
                        rs.getString("name"), rs.getString("description"), rs.getBigDecimal("price"),
                        rs.getString("currency"), rs.getBoolean("available")))
                .list();
    }

    private List<DiscoveryDtos.Hours> hours(UUID businessId) {
        return jdbc.sql("SELECT * FROM business_hours WHERE business_id = ? ORDER BY day_of_week, opens")
                .param(businessId)
                .query((rs, row) -> new DiscoveryDtos.Hours(rs.getInt("day_of_week"),
                        rs.getTime("opens").toLocalTime(), rs.getTime("closes").toLocalTime()))
                .list();
    }

    private List<UUID> photoIds(UUID businessId) {
        return jdbc.sql("SELECT id FROM business_photos WHERE business_id = ? AND NOT pending ORDER BY created_at")
                .param(businessId)
                .query(UUID.class)
                .list();
    }

    private static String select(boolean near) {
        String exactDistance = "ST_Distance(l.public_geo, " + POINT + ")";
        String distance = near
                ? "CASE WHEN b.home_based THEN ceil(" + exactDistance
                        + " / 500.0) * 500.0 ELSE " + exactDistance + " END"
                : "CAST(NULL AS double precision)";
        String distanceApproximate = near ? "b.home_based" : "false";
        String selection = """
                SELECT b.id, b.name, l.suburb, b.offers_delivery, b.offers_collection, b.identity_verified,
                       %s AS distance_approximate,
                       l.public_latitude, l.public_longitude,
                       (b.owner_id IS NOT NULL AND b.phone = b.owner_phone) AS phone_verified,
                       (SELECT string_agg(c.name, ', ' ORDER BY c.name) FROM business_categories bc
                          JOIN categories c ON c.id = bc.category_id
                         WHERE bc.business_id = b.id AND NOT bc.pending) AS category_names,
                       (SELECT p.id FROM business_photos p WHERE p.business_id = b.id AND NOT p.pending
                         ORDER BY p.created_at LIMIT 1) AS photo_id,
                       (SELECT p.title FROM promotions p WHERE p.business_id = b.id
                         AND p.ended_at IS NULL AND p.starts_at <= now() AND p.ends_at > now()
                         ORDER BY p.ends_at, p.id LIMIT 1) AS active_promotion_title,
                       (SELECT count(*)::int FROM promotions p WHERE p.business_id = b.id
                         AND p.ended_at IS NULL AND p.starts_at <= now() AND p.ends_at > now())
                         AS active_promotion_count,
                """.formatted(distanceApproximate);
        return selection + OPEN_NOW + " AS open_now, " + distance + " AS distance ";
    }

    private static Map<String, Object> clock(LocalDateTime now) {
        int today = now.getDayOfWeek().getValue();
        LocalTime time = now.toLocalTime();
        return Map.of("today", today, "yesterday", today == 1 ? 7 : today - 1, "time", Time.valueOf(time));
    }

    private static DiscoveryDtos.Card card(ResultSet rs) throws SQLException {
        return new DiscoveryDtos.Card(rs.getObject("id", UUID.class), rs.getString("name"),
                rs.getString("category_names"), rs.getString("suburb"), rs.getObject("distance", Double.class),
                rs.getBoolean("open_now"), rs.getBoolean("offers_delivery"), rs.getBoolean("offers_collection"),
                rs.getBoolean("phone_verified"), rs.getBoolean("identity_verified"),
                rs.getObject("photo_id", UUID.class), rs.getObject("public_latitude", Double.class),
                rs.getObject("public_longitude", Double.class), rs.getBoolean("distance_approximate"),
                rs.getString("active_promotion_title"), rs.getInt("active_promotion_count"));
    }
}
