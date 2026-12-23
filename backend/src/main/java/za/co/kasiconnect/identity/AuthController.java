package za.co.kasiconnect.identity;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    public record OtpRequest(@NotBlank @Size(max = 20) String phone,
            @NotBlank @Size(min = 8, max = 100) String deviceId) {
    }

    public record OtpSent(long expiresInSeconds) {
    }

    public record VerifyRequest(@NotBlank @Size(max = 20) String phone,
            @NotBlank @Pattern(regexp = "\\d{6}") String code, AuthService.Acceptance acceptance) {
    }

    public record RefreshRequest(@NotBlank @Size(max = 200) String refreshToken) {
    }

    public record MfaStatus(boolean enrolled) {
    }

    public record MfaRequest(@NotBlank @Pattern(regexp = "\\d{6}") String code) {
    }

    private final OtpService otps;
    private final AuthService auth;
    private final TokenService tokens;
    private final MfaService mfa;

    public AuthController(OtpService otps, AuthService auth, TokenService tokens, MfaService mfa) {
        this.otps = otps;
        this.auth = auth;
        this.tokens = tokens;
        this.mfa = mfa;
    }

    @PostMapping("/auth/otp/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    OtpSent request(@Valid @RequestBody OtpRequest request, HttpServletRequest http) {
        otps.send(PhoneNumbers.normalise(request.phone()), request.deviceId(), http.getRemoteAddr());
        return new OtpSent(OtpService.LIFETIME.toSeconds());
    }

    @PostMapping("/auth/otp/verify")
    TokenService.Tokens verify(@Valid @RequestBody VerifyRequest request) {
        return auth.verify(request.phone(), request.code(), request.acceptance());
    }

    @PostMapping("/auth/refresh")
    TokenService.Tokens refresh(@Valid @RequestBody RefreshRequest request) {
        return tokens.refresh(request.refreshToken());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshRequest request) {
        tokens.logout(request.refreshToken());
    }

    @GetMapping("/admin/mfa")
    MfaStatus mfaStatus(@AuthenticationPrincipal Jwt jwt) {
        return new MfaStatus(mfa.isEnrolled(UUID.fromString(jwt.getSubject())));
    }

    @PostMapping("/admin/mfa/setup")
    MfaService.Enrolment setUpMfa(@AuthenticationPrincipal Jwt jwt) {
        return mfa.enrol(UUID.fromString(jwt.getSubject()));
    }

    @PostMapping("/admin/mfa/verify")
    TokenService.Tokens verifyMfa(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MfaRequest request) {
        return mfa.verify(UUID.fromString(jwt.getSubject()), request.code());
    }
}
