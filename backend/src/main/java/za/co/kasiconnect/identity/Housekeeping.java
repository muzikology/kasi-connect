package za.co.kasiconnect.identity;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.config.AppProperties;

/** First-admin bootstrap and the retention periods stated in the privacy notice. */
@Component
public class Housekeeping implements ApplicationRunner {

    private final UserRepository users;
    private final JdbcClient jdbc;
    private final String adminPhone;

    public Housekeeping(UserRepository users, JdbcClient jdbc, AppProperties properties) {
        this.users = users;
        this.jdbc = jdbc;
        this.adminPhone = properties.adminPhone();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminPhone == null || adminPhone.isBlank()) {
            return;
        }
        String phone = PhoneNumbers.normalise(adminPhone);
        User admin = users.findByPhone(phone).orElseGet(() -> users.save(new User(phone)));
        admin.grant(Role.ADMIN);
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    @Transactional
    public void purge() {
        Instant now = Instant.now();
        jdbc.sql("DELETE FROM otp_challenges WHERE created_at < ?")
                .param(Timestamp.from(now.minus(Duration.ofDays(1))))
                .update();
        jdbc.sql("DELETE FROM refresh_tokens WHERE expires_at < ?")
                .param(Timestamp.from(now.minus(Duration.ofDays(30))))
                .update();
        jdbc.sql("UPDATE listing_reports SET ip_hash = NULL WHERE ip_hash IS NOT NULL AND created_at < ?")
                .param(Timestamp.from(now.minus(Duration.ofDays(30))))
                .update();
    }
}
