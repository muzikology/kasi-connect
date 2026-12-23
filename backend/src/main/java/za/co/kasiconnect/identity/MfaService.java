package za.co.kasiconnect.identity;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import za.co.kasiconnect.common.audit.AuditLog;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.Secrets;

@Service
public class MfaService {

    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK = Duration.ofMinutes(15);

    public record Enrolment(String secret, String uri) {
    }

    private record Stored(String secret, boolean enabled, long lastStep, int failures, Instant lockedUntil) {
    }

    private final JdbcClient jdbc;
    private final Secrets secrets;
    private final TokenService tokens;
    private final UserRepository users;
    private final AuditLog audit;

    public MfaService(JdbcClient jdbc, Secrets secrets, TokenService tokens, UserRepository users, AuditLog audit) {
        this.jdbc = jdbc;
        this.secrets = secrets;
        this.tokens = tokens;
        this.users = users;
        this.audit = audit;
    }

    public boolean isEnrolled(UUID userId) {
        return jdbc.sql("SELECT count(*) FROM admin_mfa WHERE user_id = ? AND enabled_at IS NOT NULL")
                .param(userId)
                .query(Long.class)
                .single() > 0;
    }

    public Enrolment enrol(UUID userId) {
        if (isEnrolled(userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "MFA_ALREADY_SET_UP", "An authenticator is already set up.");
        }
        User user = users.findById(userId).orElseThrow();
        byte[] secret = secrets.randomBytes(20);
        jdbc.sql("INSERT INTO admin_mfa (user_id, secret_encrypted) VALUES (?, ?) "
                + "ON CONFLICT (user_id) DO UPDATE SET secret_encrypted = excluded.secret_encrypted")
                .params(userId, secrets.encrypt(secret))
                .update();
        String encoded = Totp.base32(secret);
        return new Enrolment(encoded, "otpauth://totp/KasiConnect:" + user.getPhone().substring(1) + "?secret="
                + encoded + "&issuer=KasiConnect");
    }

    public TokenService.Tokens verify(UUID userId, String code) {
        Stored stored = jdbc.sql("SELECT * FROM admin_mfa WHERE user_id = ?")
                .param(userId)
                .query((rs, row) -> new Stored(rs.getString("secret_encrypted"), rs.getTimestamp("enabled_at") != null,
                        rs.getLong("last_used_step"), rs.getInt("failed_attempts"),
                        rs.getTimestamp("locked_until") == null ? null : rs.getTimestamp("locked_until").toInstant()))
                .optional()
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "MFA_NOT_SET_UP", "Set up first."));
        Instant now = Instant.now();
        if (stored.lockedUntil() != null && stored.lockedUntil().isAfter(now)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "MFA_LOCKED", "Too many attempts. Try later.");
        }
        byte[] secret = secrets.decrypt(stored.secret());
        long current = now.getEpochSecond() / 30;
        for (long step = current - 1; step <= current + 1; step++) {
            // The step condition makes each code single-use.
            if (step > stored.lastStep() && Totp.code(secret, step).equals(code) && use(userId, step, now) == 1) {
                if (!stored.enabled()) {
                    audit.record(userId, "MFA_ENABLED", "USER", userId, null);
                }
                return tokens.issue(users.findById(userId).orElseThrow(), true);
            }
        }
        boolean lock = stored.failures() + 1 >= MAX_FAILURES;
        jdbc.sql("UPDATE admin_mfa SET failed_attempts = ?, locked_until = ? WHERE user_id = ?")
                .params(lock ? 0 : stored.failures() + 1, lock ? Timestamp.from(now.plus(LOCK)) : null, userId)
                .update();
        throw new ApiException(HttpStatus.BAD_REQUEST, "MFA_INVALID", "That code is not valid.");
    }

    private int use(UUID userId, long step, Instant now) {
        return jdbc.sql("UPDATE admin_mfa SET last_used_step = ?, failed_attempts = 0, locked_until = NULL, "
                + "enabled_at = coalesce(enabled_at, ?) WHERE user_id = ? AND last_used_step < ?")
                .params(step, Timestamp.from(now), userId, step)
                .update();
    }
}
