package za.co.kasiconnect.discovery;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import za.co.kasiconnect.business.Areas;
import za.co.kasiconnect.business.CategoryRepository;
import za.co.kasiconnect.common.api.PageResponse;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.common.security.Secrets;
import za.co.kasiconnect.identity.ConsentService;
import za.co.kasiconnect.media.StorageService;

/** Everything a visitor can do without signing in. */
@RestController
public class DiscoveryController {

    private static final int REPORTS_PER_HOUR = 5;

    private record Photo(String key, String thumbKey, boolean pending, String status, UUID ownerId, UUID agentId) {
    }

    private final DiscoveryRepository discovery;
    private final CategoryRepository categories;
    private final Areas areas;
    private final ConsentService consents;
    private final StorageService storage;
    private final JdbcClient jdbc;
    private final Secrets secrets;
    private final Clock clock;

    public DiscoveryController(DiscoveryRepository discovery, CategoryRepository categories, Areas areas,
            ConsentService consents, StorageService storage, JdbcClient jdbc, Secrets secrets, Clock clock) {
        this.discovery = discovery;
        this.categories = categories;
        this.areas = areas;
        this.consents = consents;
        this.storage = storage;
        this.jdbc = jdbc;
        this.secrets = secrets;
        this.clock = clock;
    }

    @GetMapping("/categories")
    List<CategoryRepository.Category> categories() {
        return categories.all();
    }

    @GetMapping("/areas")
    List<Areas.Area> areas() {
        return areas.all();
    }

    @GetMapping("/legal")
    ConsentService.Legal legal() {
        return consents.legal();
    }

    @GetMapping("/search/businesses")
    PageResponse<DiscoveryDtos.Card> search(
            @RequestParam(name = "q", required = false) @Size(max = 100) String query,
            @RequestParam(name = "categoryId", required = false) UUID categoryId,
            @RequestParam(name = "lat", required = false) @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @RequestParam(name = "lng", required = false) @DecimalMin("-180") @DecimalMax("180") Double longitude,
            @RequestParam(name = "radiusKm", required = false) @DecimalMin("0.5") @DecimalMax("100") Double radiusKm,
            @RequestParam(name = "openNow", defaultValue = "false") boolean openNow,
            @RequestParam(name = "delivery", defaultValue = "false") boolean delivery,
            @RequestParam(name = "collection", defaultValue = "false") boolean collection,
            @RequestParam(name = "suburb", required = false) @Size(max = 80) String suburb,
            @RequestParam(name = "sort", required = false) String sort,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(50) int size) {
        var criteria = new DiscoveryDtos.Criteria(query, categoryId, latitude, longitude, radiusKm, openNow,
                delivery, collection, suburb, sort);
        var result = discovery.search(criteria, LocalDateTime.now(clock), size, (long) page * size);
        return PageResponse.from(new PageImpl<>(result.cards(), PageRequest.of(page, size), result.total()),
                card -> card);
    }

    @GetMapping("/businesses/{id}")
    DiscoveryDtos.Profile profile(@PathVariable("id") UUID id,
            @RequestParam(name = "lat", required = false) @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @RequestParam(name = "lng", required = false) @DecimalMin("-180") @DecimalMax("180") Double longitude) {
        return discovery.profile(id, latitude, longitude, LocalDateTime.now(clock))
                .orElseThrow(DiscoveryController::notFound);
    }

    @GetMapping("/photos/{id}")
    ResponseEntity<byte[]> photo(@PathVariable("id") UUID id,
            @RequestParam(name = "thumb", defaultValue = "false") boolean thumb, @AuthenticationPrincipal Jwt jwt) {
        Photo photo = jdbc.sql("SELECT p.storage_key, p.thumb_key, p.pending, b.status, b.owner_id, b.agent_id "
                + "FROM business_photos p JOIN businesses b ON b.id = p.business_id WHERE p.id = ?")
                .param(id)
                .query((rs, row) -> new Photo(rs.getString("storage_key"), rs.getString("thumb_key"),
                        rs.getBoolean("pending"), rs.getString("status"), rs.getObject("owner_id", UUID.class),
                        rs.getObject("agent_id", UUID.class)))
                .optional()
                .orElseThrow(DiscoveryController::notFound);
        boolean isPublic = !photo.pending() && "PUBLISHED".equals(photo.status());
        CurrentUser user = CurrentUser.from(jwt);
        if (!isPublic && (user == null || !(user.isVerifiedAdmin() || user.id().equals(photo.ownerId())
                || user.id().equals(photo.agentId())))) {
            throw notFound();
        }
        // Short public lifetime so that a suspended listing disappears from caches quickly.
        CacheControl cache = isPublic ? CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic()
                : CacheControl.noStore();
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(cache)
                .body(storage.get(thumb ? photo.thumbKey() : photo.key()));
    }

    @PostMapping("/businesses/{id}/reports")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void report(@PathVariable("id") UUID id, @Valid @RequestBody DiscoveryDtos.ReportRequest request,
            @AuthenticationPrincipal Jwt jwt, HttpServletRequest http) {
        String ipHash = secrets.keyedHash("ip", http.getRemoteAddr());
        Instant now = Instant.now();
        long recent = jdbc.sql("SELECT count(*) FROM listing_reports WHERE ip_hash = ? AND created_at > ?")
                .params(ipHash, Timestamp.from(now.minus(Duration.ofHours(1))))
                .query(Long.class)
                .single();
        if (recent >= REPORTS_PER_HOUR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "REPORT_RATE_LIMITED", "Please try again later.");
        }
        CurrentUser user = CurrentUser.from(jwt);
        int inserted = jdbc.sql("INSERT INTO listing_reports "
                + "(id, business_id, reporter_id, ip_hash, reason, details, status, created_at) "
                + "SELECT ?, b.id, ?, ?, ?, ?, 'OPEN', ? FROM businesses b WHERE b.id = ? AND b.status = 'PUBLISHED'")
                .params(UUID.randomUUID(), user == null ? null : user.id(), ipHash, request.reason().name(),
                        request.details(), Timestamp.from(now), id)
                .update();
        if (inserted == 0) {
            throw notFound();
        }
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found.");
    }
}
