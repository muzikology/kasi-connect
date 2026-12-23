package za.co.kasiconnect.identity;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import za.co.kasiconnect.common.config.AppProperties;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.Secrets;
import za.co.kasiconnect.identity.sms.SmsSender;

@Service
public class OtpService {

    static final Duration LIFETIME = Duration.ofMinutes(5);
    static final int MAX_ATTEMPTS = 5;

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);

    private record Challenge(UUID id, String codeHash) {
    }

    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final Secrets secrets;
    private final SmsSender sms;
    private final AppProperties.Otp limits;

    public OtpService(JdbcClient jdbc, TransactionTemplate transaction, Secrets secrets, SmsSender sms,
            AppProperties properties) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.secrets = secrets;
        this.sms = sms;
        this.limits = properties.otp();
    }

    public void send(String phone, String deviceId, String ip) {
        String code = String.format("%06d", secrets.randomInt(1_000_000));
        String ipHash = secrets.keyedHash("ip", ip);
        UUID id = UUID.randomUUID();

        transaction.executeWithoutResult(status -> {
            // Serialises requests for one number so the limits cannot be raced.
            jdbc.sql("SELECT pg_advisory_xact_lock(hashtext(?))").param(phone).query((rs, row) -> 0).single();
            Instant now = Instant.now();
            Instant hourAgo = now.minus(Duration.ofHours(1));
            if (count("phone", phone, now.minusSeconds(limits.resendSeconds())) > 0
                    || count("phone", phone, hourAgo) >= limits.phoneLimitPerHour()
                    || count("device_id", deviceId, hourAgo) >= limits.deviceLimitPerHour()
                    || count("ip_hash", ipHash, hourAgo) >= limits.ipLimitPerHour()) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_RATE_LIMITED",
                        "Too many codes requested. Please wait and try again.");
            }
            jdbc.sql("INSERT INTO otp_challenges (id, phone, code_hash, device_id, ip_hash, expires_at, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)")
                    .params(id, phone, hash(phone, code), deviceId, ipHash, Timestamp.from(now.plus(LIFETIME)),
                            Timestamp.from(now))
                    .update();
        });

        try {
            sms.send(phone, "Your KasiConnect code is " + code + ". It expires in 5 minutes. Do not share it.");
        } catch (SmsSender.SmsException e) {
            log.error(e.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SMS_UNAVAILABLE",
                    "We could not send the code. Please try again.");
        }
    }

    /** Checks the latest code for the number, spending one attempt. Returns the challenge to consume. */
    public UUID check(String phone, String code) {
        Instant now = Instant.now();
        Challenge challenge = jdbc.sql("SELECT id, code_hash FROM otp_challenges "
                + "WHERE phone = ? AND consumed_at IS NULL AND expires_at > ? ORDER BY created_at DESC LIMIT 1")
                .params(phone, Timestamp.from(now))
                .query((rs, row) -> new Challenge(rs.getObject("id", UUID.class), rs.getString("code_hash")))
                .optional()
                .orElseThrow(OtpService::invalid);

        // Committed on its own so a wrong guess is counted even though the request fails.
        int allowed = jdbc.sql("UPDATE otp_challenges SET attempts = attempts + 1 WHERE id = ? AND attempts < ?")
                .params(challenge.id(), MAX_ATTEMPTS)
                .update();
        boolean matches = MessageDigest.isEqual(challenge.codeHash().getBytes(StandardCharsets.US_ASCII),
                hash(phone, code).getBytes(StandardCharsets.US_ASCII));
        if (allowed == 0 || !matches) {
            throw invalid();
        }
        return challenge.id();
    }

    public void consume(UUID challengeId) {
        int updated = jdbc.sql("UPDATE otp_challenges SET consumed_at = ? WHERE id = ? AND consumed_at IS NULL")
                .params(Timestamp.from(Instant.now()), challengeId)
                .update();
        if (updated == 0) {
            throw invalid();
        }
    }

    private long count(String column, String value, Instant since) {
        return jdbc.sql("SELECT count(*) FROM otp_challenges WHERE " + column + " = ? AND created_at > ?")
                .params(value, Timestamp.from(since))
                .query(Long.class)
                .single();
    }

    private String hash(String phone, String code) {
        return secrets.keyedHash("otp", phone + "|" + code);
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "That code is wrong or has expired.");
    }
}
