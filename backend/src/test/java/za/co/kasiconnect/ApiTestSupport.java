package za.co.kasiconnect;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import za.co.kasiconnect.identity.ConsentService;
import za.co.kasiconnect.identity.sms.SmsSender;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest(properties = { "app.otp.ip-limit-per-hour=100000", "app.otp.device-limit-per-hour=100000" })
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, ApiTestSupport.Sms.class })
abstract class ApiTestSupport {

    private static final AtomicInteger NUMBERS = new AtomicInteger(1_000_000);

    static final Map<String, String> CODES = new ConcurrentHashMap<>();
    static final Map<String, String> INVITATION_CODES = new ConcurrentHashMap<>();

    @TestConfiguration(proxyBeanMethods = false)
    static class Sms {

        @Bean
        @Primary
        SmsSender capturingSms() {
            var code = Pattern.compile("\\d{6}");
            var invitation = Pattern.compile("enter code ([A-Za-z0-9_-]+) in the app");
            return (phone, message) -> {
                var found = code.matcher(message);
                if (found.find()) {
                    CODES.put(phone, found.group());
                }
                var invite = invitation.matcher(message);
                if (invite.find()) {
                    INVITATION_CODES.put(phone, invite.group(1));
                }
            };
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcTemplate jdbc;

    record Session(String phone, String access, String refresh) {
    }

    static String newPhone() {
        return "+2782" + NUMBERS.incrementAndGet();
    }

    static Map<String, Object> consent() {
        return Map.of("termsVersion", ConsentService.TERMS_VERSION, "privacyVersion",
                ConsentService.PRIVACY_VERSION, "marketing", false);
    }

    ResultActions call(HttpMethod method, String path, Session session, Object body) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, "/api/v1" + path);
        if (session != null) {
            builder.header("Authorization", "Bearer " + session.access());
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return mvc.perform(builder);
    }

    JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    void requestCode(String phone) throws Exception {
        call(HttpMethod.POST, "/auth/otp/request", null,
                Map.of("phone", phone, "deviceId", "device-" + UUID.randomUUID()));
    }

    /** Signs in a new or returning number, skipping the resend wait. */
    Session signIn(String phone) throws Exception {
        jdbc.update("DELETE FROM otp_challenges WHERE phone = ?", phone);
        requestCode(phone);
        JsonNode tokens = body(call(HttpMethod.POST, "/auth/otp/verify", null,
                Map.of("phone", phone, "code", CODES.get(phone), "acceptance", consent())));
        return new Session(phone, tokens.path("accessToken").asString(), tokens.path("refreshToken").asString());
    }
}
