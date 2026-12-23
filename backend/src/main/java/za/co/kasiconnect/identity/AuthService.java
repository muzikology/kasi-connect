package za.co.kasiconnect.identity;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AuthService {

    /** Published inside the sign-in transaction, so other modules can react to a verified number. */
    public record PhoneVerified(UUID userId, String phone) {
    }

    public record Acceptance(String termsVersion, String privacyVersion, boolean marketing) {
    }

    private final OtpService otps;
    private final UserRepository users;
    private final ConsentService consents;
    private final TokenService tokens;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;

    public AuthService(OtpService otps, UserRepository users, ConsentService consents, TokenService tokens,
            TransactionTemplate transaction, ApplicationEventPublisher events) {
        this.otps = otps;
        this.users = users;
        this.consents = consents;
        this.tokens = tokens;
        this.transaction = transaction;
        this.events = events;
    }

    public TokenService.Tokens verify(String rawPhone, String code, Acceptance acceptance) {
        String phone = PhoneNumbers.normalise(rawPhone);
        UUID challenge = otps.check(phone, code);
        boolean isNew = users.findByPhone(phone).isEmpty();
        if (isNew) {
            // Checked before the code is consumed, so the same code can be resent with consent.
            consents.requireCurrent(acceptance == null ? null : acceptance.termsVersion(),
                    acceptance == null ? null : acceptance.privacyVersion());
        }
        return transaction.execute(status -> {
            otps.consume(challenge);
            User user = users.findByPhone(phone).orElseGet(() -> users.saveAndFlush(new User(phone)));
            if (isNew) {
                consents.accept(user.getId());
                consents.setMarketing(user.getId(), acceptance.marketing());
            }
            events.publishEvent(new PhoneVerified(user.getId(), phone));
            return tokens.issue(user, false);
        });
    }
}
