package za.co.kasiconnect.identity;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import za.co.kasiconnect.common.error.ApiException;

@Service
public class ConsentService {

    /** Change whenever the legal text changes; users are then asked to accept again. */
    public static final String TERMS_VERSION = "2026-12-reviews";
    public static final String PRIVACY_VERSION = "2026-12-reviews";

    public record Legal(String termsVersion, String terms, String privacyVersion, String privacy) {
    }

    public record Consent(String type, String version, boolean granted, Instant createdAt) {
    }

    private final JdbcClient jdbc;
    private final Legal legal = new Legal(TERMS_VERSION, read("legal/terms.md"), PRIVACY_VERSION,
            read("legal/privacy.md"));

    public ConsentService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Legal legal() {
        return legal;
    }

    public void requireCurrent(String termsVersion, String privacyVersion) {
        if (!TERMS_VERSION.equals(termsVersion) || !PRIVACY_VERSION.equals(privacyVersion)) {
            throw new ApiException(HttpStatus.CONFLICT, "CONSENT_REQUIRED",
                    "Please accept the current terms and privacy notice.");
        }
    }

    public void accept(UUID userId) {
        record(userId, "TERMS", TERMS_VERSION, true);
        record(userId, "PRIVACY", PRIVACY_VERSION, true);
    }

    public void setMarketing(UUID userId, boolean granted) {
        record(userId, "MARKETING", PRIVACY_VERSION, granted);
    }

    public boolean acceptedCurrent(UUID userId) {
        return latest(userId, "TERMS", TERMS_VERSION) && latest(userId, "PRIVACY", PRIVACY_VERSION);
    }

    public boolean marketing(UUID userId) {
        return jdbc.sql("SELECT granted FROM consents WHERE user_id = ? AND type = 'MARKETING' "
                + "ORDER BY created_at DESC LIMIT 1")
                .param(userId)
                .query(Boolean.class)
                .optional()
                .orElse(false);
    }

    public List<Consent> history(UUID userId) {
        return jdbc.sql("SELECT * FROM consents WHERE user_id = ? ORDER BY created_at")
                .param(userId)
                .query((rs, row) -> new Consent(rs.getString("type"), rs.getString("version"),
                        rs.getBoolean("granted"), rs.getTimestamp("created_at").toInstant()))
                .list();
    }

    private boolean latest(UUID userId, String type, String version) {
        return jdbc.sql("SELECT count(*) FROM consents WHERE user_id = ? AND type = ? AND version = ? AND granted")
                .params(userId, type, version)
                .query(Long.class)
                .single() > 0;
    }

    private void record(UUID userId, String type, String version, boolean granted) {
        jdbc.sql("INSERT INTO consents (id, user_id, type, version, granted, created_at) VALUES (?, ?, ?, ?, ?, ?)")
                .params(UUID.randomUUID(), userId, type, version, granted, Timestamp.from(Instant.now()))
                .update();
    }

    private static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
