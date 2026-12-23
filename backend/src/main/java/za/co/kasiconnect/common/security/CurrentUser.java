package za.co.kasiconnect.common.security;

import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

/** The caller, as described by the access token; null for anonymous requests. */
public record CurrentUser(UUID id, List<String> roles, boolean mfa) {

    public static CurrentUser from(Jwt jwt) {
        if (jwt == null) {
            return null;
        }
        List<String> roles = jwt.getClaimAsStringList("roles");
        return new CurrentUser(UUID.fromString(jwt.getSubject()), roles == null ? List.of() : roles,
                Boolean.TRUE.equals(jwt.getClaimAsBoolean("mfa")));
    }

    public boolean isVerifiedAdmin() {
        return mfa && roles.contains("ADMIN");
    }
}
