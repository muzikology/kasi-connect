package za.co.kasiconnect.identity;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.JwtConfig;
import za.co.kasiconnect.common.security.Secrets;

@Service
public class TokenService {

    static final Duration ACCESS_LIFETIME = Duration.ofMinutes(15);
    static final Duration REFRESH_LIFETIME = Duration.ofDays(30);

    public record Tokens(String accessToken, String refreshToken, long expiresInSeconds) {
    }

    private record Stored(UUID id, UUID userId, UUID familyId, boolean mfa, boolean revoked, Instant expiresAt) {
    }

    private final JwtEncoder encoder;
    private final JdbcClient jdbc;
    private final Secrets secrets;
    private final UserRepository users;

    public TokenService(JwtEncoder encoder, JdbcClient jdbc, Secrets secrets, UserRepository users) {
        this.encoder = encoder;
        this.jdbc = jdbc;
        this.secrets = secrets;
        this.users = users;
    }

    public Tokens issue(User user, boolean mfa) {
        return issue(user, mfa, UUID.randomUUID());
    }

    /** Rotates the refresh token. Presenting a used one revokes every token descended from that sign-in. */
    public Tokens refresh(String refreshToken) {
        Stored stored = find(refreshToken);
        if (stored.revoked()) {
            revokeFamily(stored.familyId());
            throw expired();
        }
        if (stored.expiresAt().isBefore(Instant.now()) || revoke(stored.id()) == 0) {
            throw expired();
        }
        User user = users.findById(stored.userId()).orElseThrow(TokenService::expired);
        return issue(user, stored.mfa(), stored.familyId());
    }

    public void logout(String refreshToken) {
        jdbc.sql("SELECT family_id FROM refresh_tokens WHERE token_hash = ?")
                .param(Secrets.sha256(refreshToken))
                .query(UUID.class)
                .optional()
                .ifPresent(this::revokeFamily);
    }

    public void revokeAll(UUID userId) {
        jdbc.sql("UPDATE refresh_tokens SET revoked_at = ? WHERE user_id = ? AND revoked_at IS NULL")
                .params(Timestamp.from(Instant.now()), userId)
                .update();
    }

    private Tokens issue(User user, boolean mfa, UUID familyId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(ACCESS_LIFETIME))
                .id(UUID.randomUUID().toString())
                .claim("roles", user.getRoles().stream().map(Enum::name).sorted().toList())
                .claim("mfa", mfa)
                .build();
        String access = encoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(secrets.randomBytes(32));
        jdbc.sql("INSERT INTO refresh_tokens (id, user_id, family_id, token_hash, mfa, expires_at, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)")
                .params(UUID.randomUUID(), user.getId(), familyId, Secrets.sha256(refresh), mfa,
                        Timestamp.from(now.plus(REFRESH_LIFETIME)), Timestamp.from(now))
                .update();
        return new Tokens(access, refresh, ACCESS_LIFETIME.toSeconds());
    }

    private Stored find(String refreshToken) {
        return jdbc.sql("SELECT * FROM refresh_tokens WHERE token_hash = ?")
                .param(Secrets.sha256(refreshToken))
                .query((rs, row) -> new Stored(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                        rs.getObject("family_id", UUID.class), rs.getBoolean("mfa"),
                        rs.getTimestamp("revoked_at") != null, rs.getTimestamp("expires_at").toInstant()))
                .optional()
                .orElseThrow(TokenService::expired);
    }

    private int revoke(UUID id) {
        return jdbc.sql("UPDATE refresh_tokens SET revoked_at = ? WHERE id = ? AND revoked_at IS NULL")
                .params(Timestamp.from(Instant.now()), id)
                .update();
    }

    private void revokeFamily(UUID familyId) {
        jdbc.sql("UPDATE refresh_tokens SET revoked_at = ? WHERE family_id = ? AND revoked_at IS NULL")
                .params(Timestamp.from(Instant.now()), familyId)
                .update();
    }

    private static ApiException expired() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "SESSION_EXPIRED", "Please sign in again.");
    }
}
