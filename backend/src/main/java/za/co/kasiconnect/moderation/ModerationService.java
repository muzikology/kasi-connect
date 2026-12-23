package za.co.kasiconnect.moderation;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.business.Business;
import za.co.kasiconnect.business.BusinessDtos;
import za.co.kasiconnect.business.BusinessMapper;
import za.co.kasiconnect.business.BusinessPhoto;
import za.co.kasiconnect.business.BusinessRepository;
import za.co.kasiconnect.business.ListingStatus;
import za.co.kasiconnect.common.audit.AuditLog;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.identity.PhoneNumbers;
import za.co.kasiconnect.identity.Role;
import za.co.kasiconnect.identity.TokenService;
import za.co.kasiconnect.identity.User;
import za.co.kasiconnect.identity.UserRepository;
import za.co.kasiconnect.media.StorageCleanup;

@Service
@Transactional
public class ModerationService {

    public enum Action {
        APPROVE, REJECT, SUSPEND, REINSTATE, APPROVE_CHANGES, REJECT_CHANGES, VERIFY_IDENTITY, REVOKE_IDENTITY
    }

    public record Report(UUID id, UUID businessId, String businessName, String reason, String details,
            String status, String resolutionNote, Instant createdAt) {
    }

    private final BusinessRepository businesses;
    private final UserRepository users;
    private final TokenService tokens;
    private final AuditLog audit;
    private final JdbcClient jdbc;
    private final ApplicationEventPublisher events;

    public ModerationService(BusinessRepository businesses, UserRepository users, TokenService tokens,
            AuditLog audit, JdbcClient jdbc, ApplicationEventPublisher events) {
        this.businesses = businesses;
        this.users = users;
        this.tokens = tokens;
        this.audit = audit;
        this.jdbc = jdbc;
        this.events = events;
    }

    /** Without a status, returns everything awaiting a decision. */
    @Transactional(readOnly = true)
    public Page<BusinessDtos.ManagedBusiness> listings(ListingStatus status, Pageable requested) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(), requested.getPageSize(),
                Sort.by("submittedAt"));
        Page<Business> page = status == null ? businesses.reviewQueue(pageable)
                : businesses.findByStatus(status, pageable);
        return page.map(BusinessMapper::toManaged);
    }

    @Transactional(readOnly = true)
    public BusinessDtos.ManagedBusiness listing(UUID id) {
        return BusinessMapper.toManaged(find(id));
    }

    public BusinessDtos.ManagedBusiness decide(UUID id, Action action, String reason, Long seenVersion,
            UUID adminId) {
        Business business = find(id);
        // An approval applies only to what the administrator actually saw.
        if ((action == Action.APPROVE || action == Action.APPROVE_CHANGES)
                && !business.getVersion().equals(seenVersion)) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_CHANGED",
                    "The owner changed this listing. Reload and check it again.");
        }
        switch (action) {
            case APPROVE -> from(business, ListingStatus.PENDING_REVIEW, Business::approve);
            case REJECT -> from(business, ListingStatus.PENDING_REVIEW, b -> b.reject(reason));
            case SUSPEND -> from(business, ListingStatus.PUBLISHED, b -> b.suspend(reason));
            case REINSTATE -> from(business, ListingStatus.SUSPENDED, Business::reinstate);
            case APPROVE_CHANGES -> withChanges(business, Business::approveChanges);
            case REJECT_CHANGES -> withChanges(business, b -> {
                List<BusinessPhoto> discarded = b.rejectChanges(reason);
                events.publishEvent(new StorageCleanup.FilesOrphaned(discarded.stream()
                        .flatMap(p -> List.of(p.getStorageKey(), p.getThumbKey()).stream())
                        .toList()));
            });
            case VERIFY_IDENTITY, REVOKE_IDENTITY -> {
                boolean verified = action == Action.VERIFY_IDENTITY;
                business.setIdentityVerified(verified);
                jdbc.sql("INSERT INTO business_verifications "
                        + "(id, business_id, type, verified, note, decided_by, created_at) "
                        + "VALUES (?, ?, 'IDENTITY', ?, ?, ?, ?)")
                        .params(UUID.randomUUID(), id, verified, reason, adminId, Timestamp.from(Instant.now()))
                        .update();
            }
        }
        audit.record(adminId, "LISTING_" + action, "BUSINESS", id, reason);
        return BusinessMapper.toManaged(businesses.saveAndFlush(business));
    }

    @Transactional(readOnly = true)
    public Page<Report> reports(String status, Pageable pageable) {
        List<Report> rows = jdbc.sql("SELECT r.*, b.name AS business_name FROM listing_reports r "
                + "JOIN businesses b ON b.id = r.business_id WHERE r.status = ? ORDER BY r.created_at LIMIT ? OFFSET ?")
                .params(status, pageable.getPageSize(), pageable.getOffset())
                .query((rs, row) -> new Report(rs.getObject("id", UUID.class),
                        rs.getObject("business_id", UUID.class), rs.getString("business_name"),
                        rs.getString("reason"), rs.getString("details"), rs.getString("status"),
                        rs.getString("resolution_note"), rs.getTimestamp("created_at").toInstant()))
                .list();
        long total = jdbc.sql("SELECT count(*) FROM listing_reports WHERE status = ?")
                .param(status)
                .query(Long.class)
                .single();
        return new PageImpl<>(rows, pageable, total);
    }

    public void resolve(UUID reportId, boolean upheld, String note, UUID adminId) {
        String status = upheld ? "RESOLVED" : "DISMISSED";
        int updated = jdbc.sql("UPDATE listing_reports SET status = ?, resolution_note = ?, resolved_by = ?, "
                + "resolved_at = ? WHERE id = ? AND status = 'OPEN'")
                .params(status, note, adminId, Timestamp.from(Instant.now()), reportId)
                .update();
        if (updated == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "The report is not open.");
        }
        audit.record(adminId, "REPORT_" + status, "REPORT", reportId, note);
    }

    public void setAgent(String rawPhone, boolean granted, String reason, UUID adminId) {
        User user = users.findByPhone(PhoneNumbers.normalise(rawPhone)).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That number has not signed up yet."));
        if (granted) {
            user.grant(Role.AGENT);
        } else {
            user.revoke(Role.AGENT);
            tokens.revokeAll(user.getId());
        }
        audit.record(adminId, granted ? "AGENT_GRANTED" : "AGENT_REVOKED", "USER", user.getId(), reason);
    }

    private void from(Business business, ListingStatus required, Consumer<Business> transition) {
        if (business.getStatus() != required) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                    "This listing is " + business.getStatus() + ".");
        }
        transition.accept(business);
    }

    private void withChanges(Business business, Consumer<Business> transition) {
        if (!business.hasPendingChanges()) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "There are no changes to review.");
        }
        transition.accept(business);
    }

    private Business find(UUID id) {
        return businesses.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Listing not found."));
    }
}
