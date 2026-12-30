package za.co.kasiconnect.recommendation;

import java.io.IOException;
import java.security.MessageDigest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import za.co.kasiconnect.business.Areas;
import za.co.kasiconnect.business.BusinessDtos;
import za.co.kasiconnect.business.BusinessRepository;
import za.co.kasiconnect.business.BusinessService;
import za.co.kasiconnect.business.CategoryRepository;
import za.co.kasiconnect.common.audit.AuditLog;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.common.security.Secrets;
import za.co.kasiconnect.identity.PhoneNumbers;
import za.co.kasiconnect.identity.User;
import za.co.kasiconnect.identity.UserRepository;
import za.co.kasiconnect.identity.sms.SmsSender;
import za.co.kasiconnect.media.ImageProcessor;
import za.co.kasiconnect.media.StorageCleanup;
import za.co.kasiconnect.media.StorageService;

@Service
@Transactional
public class RecommendationService {

    private static final Duration INVITATION_LIFETIME = Duration.ofDays(7);
    private static final int PAGE_SIZE_LIMIT = 100;
    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    private record Row(
            UUID id,
            UUID submitterId,
            String name,
            String description,
            UUID categoryId,
            String categoryName,
            String suburb,
            String contactPhone,
            boolean contactPermissionGranted,
            Instant contactPermissionGrantedAt,
            boolean possibleDuplicate,
            String photoKey,
            String photoThumbKey,
            String status,
            UUID businessId,
            String businessStatus,
            Instant createdAt,
            Instant updatedAt) {
    }

    private record Invite(UUID recommendationId, String phone, Instant expiresAt, Instant consumedAt) {
    }

    private final JdbcClient jdbc;
    private final CategoryRepository categories;
    private final Areas areas;
    private final BusinessService businesses;
    private final BusinessRepository businessRepository;
    private final UserRepository users;
    private final ImageProcessor images;
    private final StorageService storage;
    private final ApplicationEventPublisher events;
    private final Secrets secrets;
    private final SmsSender sms;
    private final AuditLog audit;

    public RecommendationService(
            JdbcClient jdbc,
            CategoryRepository categories,
            Areas areas,
            BusinessService businesses,
            BusinessRepository businessRepository,
            UserRepository users,
            ImageProcessor images,
            StorageService storage,
            ApplicationEventPublisher events,
            Secrets secrets,
            SmsSender sms,
            AuditLog audit) {
        this.jdbc = jdbc;
        this.categories = categories;
        this.areas = areas;
        this.businesses = businesses;
        this.businessRepository = businessRepository;
        this.users = users;
        this.images = images;
        this.storage = storage;
        this.events = events;
        this.secrets = secrets;
        this.sms = sms;
        this.audit = audit;
    }

    public RecommendationDtos.MyRecommendation submit(
            RecommendationDtos.Submission request, MultipartFile upload, CurrentUser user) throws IOException {
        var existing = find(request.id());
        if (existing != null) {
            if (!existing.submitterId().equals(user.id())) {
                throw conflict("RECOMMENDATION_ID_TAKEN", "This recommendation could not be saved.");
            }
            return myView(existing);
        }

        String name = request.name().strip();
        String suburb = areas.find(request.suburb().strip())
                .map(Areas.Area::name)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_AREA",
                        "Choose an available suburb or area."));
        if (!categories.allExist(Set.of(request.categoryId()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_CATEGORY", "Choose a listed category.");
        }
        String description = clean(request.description());
        String contactPhone = clean(request.contactPhone()) == null
                ? null
                : PhoneNumbers.normalise(request.contactPhone());
        if ((contactPhone != null) != request.contactPermissionGranted()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CONTACT_PERMISSION_REQUIRED",
                    "Confirm permission to share and use the contact number, or leave it empty.");
        }

        if (duplicateFromSameSubmitter(user.id(), name, suburb)) {
            throw conflict("DUPLICATE_RECOMMENDATION",
                    "You have already recommended a business with this name in this area.");
        }

        List<RecommendationDtos.DuplicateCandidate> matches = duplicateCandidates(name, suburb);
        boolean hasPotentialDuplicate = hasPotentialDuplicate(name, suburb);
        if (!matches.isEmpty() && !request.confirmPotentialDuplicates()) {
            throw conflict("POTENTIAL_DUPLICATE",
                    "Check the possible matching businesses before submitting this recommendation.");
        }

        UUID photoId = upload == null || upload.isEmpty() ? null : UUID.randomUUID();
        String photoKey = photoId == null ? null : "recommendations/" + request.id() + "/" + photoId;
        Instant now = Instant.now();
        try {
            ImageProcessor.Processed processed = photoKey == null ? null : images.process(upload.getBytes());
            if (photoKey != null) {
                storage.put(photoKey + ".jpg", processed.image());
                storage.put(photoKey + "-thumb.jpg", processed.thumbnail());
            }
            jdbc.sql("""
                    INSERT INTO community_recommendations
                        (id, submitter_id, name, description, category_id, suburb, contact_phone,
                         contact_permission, contact_permission_at, photo_key, photo_thumb_key, status,
                         possible_duplicate, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'SUBMITTED', ?, ?, ?)
                    """)
                    .params(request.id(), user.id(), name, description, request.categoryId(), suburb, contactPhone,
                            request.contactPermissionGranted(),
                            request.contactPermissionGranted() ? Timestamp.from(now) : null,
                            photoKey == null ? null : photoKey + ".jpg",
                            photoKey == null ? null : photoKey + "-thumb.jpg",
                            hasPotentialDuplicate, Timestamp.from(now), Timestamp.from(now))
                    .update();
        } catch (RuntimeException e) {
            if (photoKey != null) {
                cleanupPhotoFiles(photoKey);
            }
            throw e;
        }
        return myView(find(request.id()));
    }

    @Transactional(readOnly = true)
    public List<RecommendationDtos.DuplicateCandidate> duplicates(String name, String suburb) {
        String cleanName = clean(name);
        String cleanSuburb = clean(suburb);
        if (cleanName == null || cleanSuburb == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DUPLICATE_QUERY",
                    "Enter a business name and suburb to check for matches.");
        }
        return duplicateCandidates(cleanName, cleanSuburb);
    }

    @Transactional(readOnly = true)
    public List<RecommendationDtos.MyRecommendation> mine(CurrentUser user) {
        return jdbc.sql("SELECT " + SELECT_COLUMNS + " FROM community_recommendations r "
                        + "LEFT JOIN businesses b ON b.id = r.business_id "
                        + "JOIN categories c ON c.id = r.category_id "
                        + "WHERE r.submitter_id = ? ORDER BY r.created_at DESC, r.id")
                .param(user.id())
                .query((rs, row) -> myView(readRow(rs)))
                .list();
    }

    @Transactional(readOnly = true)
    public List<RecommendationDtos.Exported> export(UUID userId) {
        return jdbc.sql("SELECT " + SELECT_COLUMNS + " FROM community_recommendations r "
                        + "LEFT JOIN businesses b ON b.id = r.business_id "
                        + "JOIN categories c ON c.id = r.category_id "
                        + "WHERE r.submitter_id = ? ORDER BY r.created_at, r.id")
                .param(userId)
                .query((rs, row) -> {
                    Row recommendation = readRow(rs);
                    return new RecommendationDtos.Exported(
                            recommendation.id(),
                            recommendation.name(),
                            recommendation.description(),
                            recommendation.categoryId(),
                            recommendation.suburb(),
                            recommendation.contactPhone(),
                            recommendation.contactPermissionGranted(),
                            recommendation.contactPermissionGrantedAt(),
                            effectiveStatus(recommendation),
                            recommendation.createdAt());
                })
                .list();
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<RecommendationDtos.AdminRecommendation> adminList(
            String status, Pageable requested) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(),
                Math.min(requested.getPageSize(), PAGE_SIZE_LIMIT), requested.getSort());
        String where = status == null ? "" : "WHERE r.status = ?";
        var query = jdbc.sql("SELECT " + SELECT_COLUMNS + " FROM community_recommendations r "
                + "LEFT JOIN businesses b ON b.id = r.business_id "
                + "JOIN categories c ON c.id = r.category_id " + where
                + " ORDER BY r.created_at, r.id LIMIT ? OFFSET ?");
        if (status != null) {
            query.param(status);
        }
        List<RecommendationDtos.AdminRecommendation> rows = query
                .params(pageable.getPageSize(), pageable.getOffset())
                .query((rs, row) -> adminView(readRow(rs)))
                .list();
        var count = jdbc.sql("SELECT count(*) FROM community_recommendations r " + where);
        long total = (status == null ? count : count.param(status)).query(Long.class).single();
        return new org.springframework.data.domain.PageImpl<>(rows, pageable, total);
    }

    public void markUnderReview(UUID id, String reason, UUID adminId) {
        Row recommendation = requiredForUpdate(id);
        if (!"SUBMITTED".equals(recommendation.status())) {
            throw invalidState();
        }
        updateStatus(id, "SUBMITTED", "UNDER_REVIEW");
        audit.record(adminId, "RECOMMENDATION_UNDER_REVIEW", "RECOMMENDATION", id, reason);
    }

    public void inviteOwner(UUID id, String reason, UUID adminId) {
        Row recommendation = requiredForUpdate(id);
        if (!recommendation.contactPermissionGranted() || recommendation.contactPhone() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "CONTACT_PERMISSION_REQUIRED",
                    "The recommender has not provided permission to contact this business.");
        }
        if (!"UNDER_REVIEW".equals(recommendation.status())
                && !"AWAITING_OWNER_CONFIRMATION".equals(recommendation.status())) {
            throw invalidState();
        }
        if (recommendation.businessId() != null) {
            throw conflict("ALREADY_CLAIMED", "This recommendation has already been claimed.");
        }

        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(secrets.randomBytes(16));
        Instant now = Instant.now();
        jdbc.sql("DELETE FROM recommendation_claim_invitations WHERE recommendation_id = ?")
                .param(id)
                .update();
        jdbc.sql("""
                INSERT INTO recommendation_claim_invitations
                    (id, recommendation_id, phone, token_hash, expires_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """)
                .params(UUID.randomUUID(), id, recommendation.contactPhone(),
                        secrets.keyedHash("recommendation-invite", token),
                        Timestamp.from(now.plus(INVITATION_LIFETIME)), Timestamp.from(now))
                .update();
        updateStatus(id, recommendation.status(), "AWAITING_OWNER_CONFIRMATION");
        try {
            sms.send(recommendation.contactPhone(),
                    "KasiConnect business invitation. Sign in with this number, then enter code " + token
                            + " in the app to confirm " + recommendation.name()
                            + ". Expires in 7 days. Do not share it.");
        } catch (SmsSender.SmsException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SMS_UNAVAILABLE",
                    "We could not send the owner invitation. Please try again.");
        }
        audit.record(adminId, "RECOMMENDATION_OWNER_INVITED", "RECOMMENDATION", id, reason);
    }

    public void reject(UUID id, String reason, UUID adminId) {
        Row recommendation = requiredForUpdate(id);
        if (!Set.of("SUBMITTED", "UNDER_REVIEW", "AWAITING_OWNER_CONFIRMATION")
                .contains(recommendation.status()) || recommendation.businessId() != null) {
            throw invalidState();
        }
        updateStatus(id, recommendation.status(), "REJECTED");
        jdbc.sql("DELETE FROM recommendation_claim_invitations WHERE recommendation_id = ?")
                .param(id)
                .update();
        jdbc.sql("UPDATE community_recommendations SET contact_phone = NULL WHERE id = ?")
                .param(id)
                .update();
        deletePhoto(recommendation);
        audit.record(adminId, "RECOMMENDATION_REJECTED", "RECOMMENDATION", id, reason);
    }

    public RecommendationDtos.ClaimResult claim(String rawToken, CurrentUser caller) {
        String token = rawToken.strip();
        String tokenHash = secrets.keyedHash("recommendation-invite", token);
        UUID recommendationId = jdbc.sql("SELECT recommendation_id FROM recommendation_claim_invitations "
                        + "WHERE token_hash = ?")
                .param(tokenHash)
                .query(UUID.class)
                .optional()
                .orElseThrow(RecommendationService::invalidInvitation);
        Row recommendation = requiredForUpdate(recommendationId);
        Invite invite = jdbc.sql("""
                SELECT recommendation_id, phone, expires_at, consumed_at
                FROM recommendation_claim_invitations
                WHERE token_hash = ?
                FOR UPDATE
                """)
                .param(tokenHash)
                .query((rs, row) -> new Invite(
                        rs.getObject("recommendation_id", UUID.class),
                        rs.getString("phone"),
                        rs.getTimestamp("expires_at").toInstant(),
                        rs.getTimestamp("consumed_at") == null
                                ? null
                                : rs.getTimestamp("consumed_at").toInstant()))
                .optional()
                .orElseThrow(RecommendationService::invalidInvitation);
        Instant now = Instant.now();
        if (invite.consumedAt() != null || !invite.expiresAt().isAfter(now)) {
            throw invalidInvitation();
        }
        if (!invite.recommendationId().equals(recommendation.id())) {
            throw invalidInvitation();
        }
        User owner = users.findById(caller.id()).orElseThrow(RecommendationService::invalidInvitation);
        if (!MessageDigest.isEqual(invite.phone().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                owner.getPhone().getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw invalidInvitation();
        }

        if (!"AWAITING_OWNER_CONFIRMATION".equals(recommendation.status())
                || recommendation.businessId() != null) {
            throw invalidInvitation();
        }
        BusinessDtos.BusinessRequest request = new BusinessDtos.BusinessRequest(
                null,
                recommendation.name(),
                recommendation.description(),
                owner.getPhone(),
                null,
                Set.of(recommendation.categoryId()),
                false,
                true,
                false,
                new BusinessDtos.LocationRequest(null, null, recommendation.suburb(), null, null));
        BusinessDtos.ManagedBusiness business = businesses.create(request, caller);
        businessRepository.flush();
        int consumed = jdbc.sql("UPDATE recommendation_claim_invitations SET consumed_at = ? "
                        + "WHERE token_hash = ? AND consumed_at IS NULL AND expires_at > ?")
                .params(Timestamp.from(now), tokenHash, Timestamp.from(now))
                .update();
        if (consumed != 1) {
            throw invalidInvitation();
        }
        int linked = jdbc.sql("UPDATE community_recommendations "
                        + "SET business_id = ?, status = 'OWNER_CONFIRMED', contact_phone = NULL, updated_at = ? "
                        + "WHERE id = ? AND status = 'AWAITING_OWNER_CONFIRMATION' AND business_id IS NULL")
                .params(business.id(), Timestamp.from(now), recommendation.id())
                .update();
        if (linked != 1) {
            throw invalidInvitation();
        }
        jdbc.sql("DELETE FROM recommendation_claim_invitations WHERE token_hash = ?")
                .param(tokenHash)
                .update();
        deletePhoto(recommendation);
        audit.record(caller.id(), "RECOMMENDATION_OWNER_CONFIRMED", "RECOMMENDATION", recommendation.id(),
                "Owner verified phone and claimed the listing");
        Row claimed = required(recommendation.id());
        return new RecommendationDtos.ClaimResult(myView(claimed), business.id());
    }

    @Transactional(readOnly = true)
    public byte[] adminPhoto(UUID id) {
        Row recommendation = required(id);
        if (recommendation.photoKey() == null) {
            throw notFound();
        }
        return storage.get(recommendation.photoKey());
    }

    public void deleteSubmittedBy(UUID userId) {
        List<Row> rows = jdbc.sql("SELECT " + SELECT_COLUMNS + " FROM community_recommendations r "
                        + "LEFT JOIN businesses b ON b.id = r.business_id "
                        + "JOIN categories c ON c.id = r.category_id WHERE r.submitter_id = ?")
                .param(userId)
                .query((rs, row) -> readRow(rs))
                .list();
        rows.forEach(this::deletePhoto);
        jdbc.sql("DELETE FROM community_recommendations WHERE submitter_id = ?").param(userId).update();
    }

    @Scheduled(fixedDelayString = "PT12H", initialDelayString = "PT5M")
    public void purgeExpiredInvitations() {
        Instant now = Instant.now();
        jdbc.sql("DELETE FROM recommendation_claim_invitations "
                        + "WHERE expires_at <= ? OR consumed_at IS NOT NULL")
                .param(Timestamp.from(now))
                .update();
    }

    private static final String SELECT_COLUMNS = """
            r.id, r.submitter_id, r.name, r.description, r.category_id, r.suburb,
            r.contact_phone, r.contact_permission, r.contact_permission_at, r.possible_duplicate,
            r.photo_key, r.photo_thumb_key, r.status, r.business_id,
            c.name AS category_name, b.status AS business_status, r.created_at, r.updated_at
            """;

    private static Row readRow(ResultSet rs) throws SQLException {
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        return new Row(
                rs.getObject("id", UUID.class),
                rs.getObject("submitter_id", UUID.class),
                rs.getString("name"),
                rs.getString("description"),
                rs.getObject("category_id", UUID.class),
                rs.getString("category_name"),
                rs.getString("suburb"),
                rs.getString("contact_phone"),
                rs.getBoolean("contact_permission"),
                rs.getTimestamp("contact_permission_at") == null
                        ? null
                        : rs.getTimestamp("contact_permission_at").toInstant(),
                rs.getBoolean("possible_duplicate"),
                rs.getString("photo_key"),
                rs.getString("photo_thumb_key"),
                rs.getString("status"),
                rs.getObject("business_id", UUID.class),
                rs.getString("business_status"),
                created.toInstant(),
                updated.toInstant());
    }

    private Row find(UUID id) {
        return jdbc.sql("SELECT " + SELECT_COLUMNS + " FROM community_recommendations r "
                        + "LEFT JOIN businesses b ON b.id = r.business_id "
                        + "JOIN categories c ON c.id = r.category_id WHERE r.id = ?")
                .param(id)
                .query((rs, row) -> readRow(rs))
                .optional()
                .orElse(null);
    }

    private Row required(UUID id) {
        Row row = find(id);
        if (row == null) {
            throw notFound();
        }
        return row;
    }

    private Row requiredForUpdate(UUID id) {
        Row row = jdbc.sql("SELECT " + SELECT_COLUMNS + " FROM community_recommendations r "
                        + "LEFT JOIN businesses b ON b.id = r.business_id "
                        + "JOIN categories c ON c.id = r.category_id WHERE r.id = ? FOR UPDATE OF r")
                .param(id)
                .query((rs, rowNumber) -> readRow(rs))
                .optional()
                .orElseThrow(RecommendationService::notFound);
        return row;
    }

    private void cleanupPhotoFiles(String baseKey) {
        for (String key : List.of(baseKey + ".jpg", baseKey + "-thumb.jpg")) {
            try {
                storage.delete(key);
            } catch (RuntimeException e) {
                log.error("Could not clean up recommendation photo {}", key, e);
            }
        }
    }

    private List<RecommendationDtos.DuplicateCandidate> duplicateCandidates(String name, String suburb) {
        return jdbc.sql("""
                SELECT b.id AS business_id, b.name, l.suburb
                FROM businesses b
                JOIN business_locations l ON l.business_id = b.id
                WHERE b.status = 'PUBLISHED'
                  AND lower(l.suburb) = lower(?)
                  AND (lower(b.name) = lower(?) OR similarity(lower(b.name), lower(?)) >= 0.55)
                ORDER BY similarity(lower(b.name), lower(?)) DESC, b.name
                LIMIT 5
                """)
                .params(suburb, name, name, name)
                .query((rs, row) -> new RecommendationDtos.DuplicateCandidate(
                        rs.getObject("business_id", UUID.class), rs.getString("name"), rs.getString("suburb")))
                .list();
    }

    private boolean hasPotentialDuplicate(String name, String suburb) {
        return jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1
                    FROM businesses b
                    JOIN business_locations l ON l.business_id = b.id
                    WHERE b.status IN ('PENDING_REVIEW', 'PUBLISHED', 'SUSPENDED')
                      AND lower(l.suburb) = lower(?)
                      AND (lower(b.name) = lower(?) OR similarity(lower(b.name), lower(?)) >= 0.55)
                    UNION ALL
                    SELECT 1
                    FROM community_recommendations r
                    WHERE r.status <> 'REJECTED'
                      AND lower(r.suburb) = lower(?)
                      AND (lower(r.name) = lower(?) OR similarity(lower(r.name), lower(?)) >= 0.55)
                )
                """)
                .params(suburb, name, name, suburb, name, name)
                .query(Boolean.class)
                .single();
    }

    private boolean duplicateFromSameSubmitter(UUID submitterId, String name, String suburb) {
        return jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM community_recommendations
                    WHERE submitter_id = ? AND status <> 'REJECTED'
                      AND lower(name) = lower(?) AND lower(suburb) = lower(?)
                )
                """)
                .params(submitterId, name, suburb)
                .query(Boolean.class)
                .single();
    }

    private void updateStatus(UUID id, String expected, String next) {
        int updated = jdbc.sql("UPDATE community_recommendations SET status = ?, updated_at = ? "
                        + "WHERE id = ? AND status = ?")
                .params(next, Timestamp.from(Instant.now()), id, expected)
                .update();
        if (updated != 1) {
            throw invalidState();
        }
    }

    private void deletePhoto(Row recommendation) {
        if (recommendation.photoKey() != null) {
            events.publishEvent(new StorageCleanup.FilesOrphaned(
                    List.of(recommendation.photoKey(), recommendation.photoThumbKey())));
            jdbc.sql("UPDATE community_recommendations SET photo_key = NULL, photo_thumb_key = NULL, updated_at = ? "
                            + "WHERE id = ?")
                    .params(Timestamp.from(Instant.now()), recommendation.id())
                    .update();
        }
    }

    private static RecommendationDtos.MyRecommendation myView(Row row) {
        return new RecommendationDtos.MyRecommendation(row.id(), row.name(), row.categoryId(), row.suburb(),
                effectiveStatus(row), row.photoKey() != null, row.createdAt(), row.updatedAt());
    }

    private static RecommendationDtos.AdminRecommendation adminView(Row row) {
        return new RecommendationDtos.AdminRecommendation(
                row.id(),
                row.submitterId(),
                row.name(),
                row.description(),
                row.categoryId(),
                row.categoryName(),
                row.suburb(),
                row.contactPhone(),
                row.contactPermissionGranted(),
                row.possibleDuplicate(),
                row.photoKey() != null,
                row.businessId(),
                effectiveStatus(row),
                row.createdAt(),
                row.updatedAt());
    }

    private static String effectiveStatus(Row row) {
        if (row.businessStatus() != null) {
            return switch (row.businessStatus()) {
                case "PENDING_REVIEW" -> "UNDER_REVIEW";
                case "PUBLISHED", "SUSPENDED" -> "PUBLISHED";
                case "REJECTED" -> "REJECTED";
                default -> "AWAITING_OWNER_CONFIRMATION";
            };
        }
        if ("OWNER_CONFIRMED".equals(row.status())) {
            return "AWAITING_OWNER_CONFIRMATION";
        }
        return row.status();
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ApiException invalidInvitation() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVITATION_INVALID",
                "That invitation code is invalid or has expired.");
    }

    private static ApiException invalidState() {
        return conflict("INVALID_STATE", "This recommendation cannot be changed in its current state.");
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Recommendation not found.");
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
