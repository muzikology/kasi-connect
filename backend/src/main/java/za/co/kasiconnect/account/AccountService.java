package za.co.kasiconnect.account;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.business.BusinessMapper;
import za.co.kasiconnect.business.BusinessRepository;
import za.co.kasiconnect.business.BusinessService;
import za.co.kasiconnect.common.audit.AuditLog;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.identity.ConsentService;
import za.co.kasiconnect.identity.User;
import za.co.kasiconnect.identity.UserRepository;
import za.co.kasiconnect.recommendation.RecommendationService;

@Service
@Transactional
public class AccountService {

    private final UserRepository users;
    private final ConsentService consents;
    private final BusinessRepository businesses;
    private final BusinessService businessService;
    private final AuditLog audit;
    private final JdbcClient jdbc;
    private final RecommendationService recommendations;

    public AccountService(UserRepository users, ConsentService consents, BusinessRepository businesses,
            BusinessService businessService, AuditLog audit, JdbcClient jdbc, RecommendationService recommendations) {
        this.users = users;
        this.consents = consents;
        this.businesses = businesses;
        this.businessService = businessService;
        this.audit = audit;
        this.jdbc = jdbc;
        this.recommendations = recommendations;
    }

    @Transactional(readOnly = true)
    public AccountController.Me me(UUID id) {
        return view(user(id));
    }

    public AccountController.Me rename(UUID id, String name) {
        User user = user(id);
        user.rename(name == null || name.isBlank() ? null : name.strip());
        return view(user);
    }

    public AccountController.Me marketing(UUID id, boolean granted) {
        consents.setMarketing(id, granted);
        return view(user(id));
    }

    public AccountController.Me accept(UUID id, String termsVersion, String privacyVersion) {
        consents.requireCurrent(termsVersion, privacyVersion);
        consents.accept(id);
        return view(user(id));
    }

    @Transactional(readOnly = true)
    public AccountController.Export export(UUID id) {
        User user = user(id);
        var reports = jdbc.sql("SELECT * FROM listing_reports WHERE reporter_id = ? ORDER BY created_at")
                .param(id)
                .query((rs, row) -> new AccountController.ReportMade(rs.getString("reason"), rs.getString("details"),
                        rs.getTimestamp("created_at").toInstant()))
                .list();
        var notifications = jdbc.sql("""
                SELECT id, notification_type, order_id, enquiry_id, recipient_role, created_at, read_at
                FROM notifications WHERE user_id = ? ORDER BY created_at, id
                """)
                .param(id)
                .query((rs, row) -> {
                    var readAt = rs.getTimestamp("read_at");
                    return new AccountController.NotificationMade(
                            rs.getObject("id", UUID.class),
                            rs.getString("notification_type"),
                            rs.getObject("order_id", UUID.class),
                            rs.getObject("enquiry_id", UUID.class),
                            rs.getString("recipient_role"),
                            rs.getTimestamp("created_at").toInstant(),
                            readAt == null ? null : readAt.toInstant());
                })
                .list();
        var enquiries = jdbc.sql("""
                SELECT id, business_id, business_name, message, status, created_at, handled_at
                FROM enquiries WHERE customer_id = ? ORDER BY created_at, id
                """)
                .param(id)
                .query((rs, row) -> {
                    var handledAt = rs.getTimestamp("handled_at");
                    return new AccountController.EnquiryMade(
                            rs.getObject("id", UUID.class),
                            rs.getObject("business_id", UUID.class),
                            rs.getString("business_name"),
                            rs.getString("message"),
                            rs.getString("status"),
                            rs.getTimestamp("created_at").toInstant(),
                            handledAt == null ? null : handledAt.toInstant());
                })
                .list();
        var favourites = jdbc.sql("""
                SELECT business_id, created_at FROM favourites
                WHERE user_id = ? ORDER BY created_at, business_id
                """)
                .param(id)
                .query((rs, row) -> new AccountController.FavoriteMade(
                        rs.getObject("business_id", UUID.class),
                        rs.getTimestamp("created_at").toInstant()))
                .list();
        return new AccountController.Export(view(user), user.getCreatedAt(), consents.history(id),
                businesses.findByOwnerIdOrOwnerPhone(id, user.getPhone()).stream()
                        .map(BusinessMapper::toManaged)
                        .toList(),
                reports,
                notifications,
                favourites,
                enquiries,
                recommendations.export(id));
    }

    public void delete(UUID id) {
        User user = user(id);
        recommendations.deleteSubmittedBy(id);
        businesses.findByOwnerIdOrOwnerPhone(id, user.getPhone()).forEach(businessService::remove);
        businesses.flush();
        jdbc.sql("DELETE FROM otp_challenges WHERE phone = ?").param(user.getPhone()).update();
        // Roles, consents, sessions and MFA go with the user through foreign keys.
        users.delete(user);
        audit.record(id, "ACCOUNT_DELETED", "USER", id, "Requested by the account holder");
    }

    private AccountController.Me view(User user) {
        return new AccountController.Me(user.getId(), user.getPhone(), user.getDisplayName(),
                user.getRoles().stream().map(Enum::name).sorted().toList(), consents.marketing(user.getId()),
                !consents.acceptedCurrent(user.getId()));
    }

    private User user(UUID id) {
        return users.findById(id).orElseThrow(
                () -> new ApiException(HttpStatus.UNAUTHORIZED, "SESSION_EXPIRED", "Please sign in again."));
    }
}
