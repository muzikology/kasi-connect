package za.co.kasiconnect.account;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import za.co.kasiconnect.business.BusinessDtos;
import za.co.kasiconnect.identity.ConsentService;
import za.co.kasiconnect.recommendation.RecommendationDtos;

/** The signed-in person's own data: view, correct, export and delete (POPIA). */
@RestController
public class AccountController {

    public record Me(UUID id, String phone, String displayName, List<String> roles, boolean marketingOptIn,
            boolean consentRequired) {
    }

    public record Export(Me profile, Instant memberSince, List<ConsentService.Consent> consents,
            List<BusinessDtos.ManagedBusiness> businesses, List<ReportMade> reports,
            List<NotificationMade> notifications, List<FavoriteMade> favourites, List<EnquiryMade> enquiries,
            List<RecommendationDtos.Exported> recommendations) {
    }

    public record ReportMade(String reason, String details, Instant createdAt) {
    }

    public record NotificationMade(UUID id, String type, UUID orderId, UUID enquiryId, String recipientRole,
            Instant createdAt, Instant readAt) {
    }

    public record FavoriteMade(UUID businessId, Instant savedAt) {
    }

    public record EnquiryMade(UUID id, UUID businessId, String businessName, String message, String status,
            Instant createdAt, Instant handledAt) {
    }

    public record ProfileUpdate(@Size(max = 80) String displayName) {
    }

    public record Marketing(@NotNull Boolean granted) {
    }

    public record Acceptance(@NotBlank String termsVersion, @NotBlank String privacyVersion) {
    }

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/me")
    Me me(@AuthenticationPrincipal Jwt jwt) {
        return accounts.me(id(jwt));
    }

    @PatchMapping("/me")
    Me update(@Valid @RequestBody ProfileUpdate request, @AuthenticationPrincipal Jwt jwt) {
        return accounts.rename(id(jwt), request.displayName());
    }

    @PutMapping("/me/consents/marketing")
    Me marketing(@Valid @RequestBody Marketing request, @AuthenticationPrincipal Jwt jwt) {
        return accounts.marketing(id(jwt), request.granted());
    }

    @PostMapping("/me/consents")
    Me accept(@Valid @RequestBody Acceptance request, @AuthenticationPrincipal Jwt jwt) {
        return accounts.accept(id(jwt), request.termsVersion(), request.privacyVersion());
    }

    @GetMapping("/me/export")
    Export export(@AuthenticationPrincipal Jwt jwt) {
        return accounts.export(id(jwt));
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt) {
        accounts.delete(id(jwt));
    }

    private static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
