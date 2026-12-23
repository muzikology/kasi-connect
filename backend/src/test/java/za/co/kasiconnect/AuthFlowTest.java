package za.co.kasiconnect;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthFlowTest extends ApiTestSupport {

    @Test
    void newNumberMustAcceptTermsAndCanThenReuseTheSameCode() throws Exception {
        String phone = newPhone();
        requestCode(phone);
        var withoutConsent = Map.of("phone", phone, "code", CODES.get(phone));

        call(HttpMethod.POST, "/auth/otp/verify", null, withoutConsent)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
        call(HttpMethod.POST, "/auth/otp/verify", null,
                Map.of("phone", phone, "code", CODES.get(phone), "acceptance", consent()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        call(HttpMethod.POST, "/auth/otp/verify", null, withoutConsent)
                .andExpect(jsonPath("$.code").value("OTP_INVALID"));
    }

    @Test
    void codesAreStoredHashedAndGuessesAreLimited() throws Exception {
        String phone = newPhone();
        requestCode(phone);
        String code = CODES.get(phone);
        String wrong = code.equals("000000") ? "111111" : "000000";

        assertThat(jdbc.queryForObject("SELECT code_hash FROM otp_challenges WHERE phone = ?", String.class, phone))
                .hasSize(64)
                .doesNotContain(code);

        for (int attempt = 0; attempt < 5; attempt++) {
            call(HttpMethod.POST, "/auth/otp/verify", null, Map.of("phone", phone, "code", wrong))
                    .andExpect(status().isBadRequest());
        }
        call(HttpMethod.POST, "/auth/otp/verify", null,
                Map.of("phone", phone, "code", code, "acceptance", consent()))
                .andExpect(jsonPath("$.code").value("OTP_INVALID"));
    }

    @Test
    void aSecondCodeWithinAMinuteIsRefused() throws Exception {
        var request = Map.of("phone", newPhone(), "deviceId", "device-123456");

        call(HttpMethod.POST, "/auth/otp/request", null, request).andExpect(status().isAccepted());
        call(HttpMethod.POST, "/auth/otp/request", null, request)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("OTP_RATE_LIMITED"));
    }

    @Test
    void refreshRotatesAndReuseEndsTheWholeSession() throws Exception {
        Session session = signIn(newPhone());
        var first = Map.of("refreshToken", session.refresh());

        String second = body(call(HttpMethod.POST, "/auth/refresh", null, first)).path("refreshToken").asString();
        assertThat(second).isNotBlank().isNotEqualTo(session.refresh());

        call(HttpMethod.POST, "/auth/refresh", null, first).andExpect(status().isUnauthorized());
        call(HttpMethod.POST, "/auth/refresh", null, Map.of("refreshToken", second))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedRoutesNeedASignedToken() throws Exception {
        call(HttpMethod.GET, "/me", null, null).andExpect(status().isUnauthorized());
        call(HttpMethod.GET, "/me", new Session("", "not.a.token", ""), null).andExpect(status().isUnauthorized());
        call(HttpMethod.GET, "/admin/reports", signIn(newPhone()), null).andExpect(status().isForbidden());
    }

    @Test
    void accountCanBeViewedChangedExportedAndDeleted() throws Exception {
        String phone = newPhone();
        Session session = signIn(phone);

        call(HttpMethod.PATCH, "/me", session, Map.of("displayName", "Thandi"))
                .andExpect(jsonPath("$.displayName").value("Thandi"))
                .andExpect(jsonPath("$.consentRequired").value(false))
                .andExpect(jsonPath("$.marketingOptIn").value(false));
        call(HttpMethod.PUT, "/me/consents/marketing", session, Map.of("granted", true))
                .andExpect(jsonPath("$.marketingOptIn").value(true));
        call(HttpMethod.GET, "/me/export", session, null)
                .andExpect(jsonPath("$.consents.length()").value(4));

        call(HttpMethod.DELETE, "/me", session, null).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE phone = ?", Long.class, phone)).isZero();
        call(HttpMethod.POST, "/auth/refresh", null, Map.of("refreshToken", session.refresh()))
                .andExpect(status().isUnauthorized());
    }
}
