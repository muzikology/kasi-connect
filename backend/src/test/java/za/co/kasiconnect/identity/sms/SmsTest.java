package za.co.kasiconnect.identity.sms;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import za.co.kasiconnect.common.config.AppProperties;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

class SmsTest {

    private static AppProperties properties(String provider) {
        return new AppProperties(null, null, null, new AppProperties.Sms(provider, null, null, "target/outbox"),
                null, null);
    }

    @Test
    void productionRefusesTheDevelopmentOutboxAndMissingCredentials() {
        var production = new MockEnvironment();
        production.setActiveProfiles("prod");

        assertThatThrownBy(() -> new SmsConfig().smsSender(properties("dev"), production))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SmsConfig().smsSender(properties("smsportal"), production))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void sendsTheDocumentedSmsPortalRequest() {
        RestClient.Builder builder = RestClient.builder();
        SmsPortalSender sender = sender(builder, withSuccessBody(1));

        sender.send("+27821234567", "Hello");
    }

    @Test
    void reportsARejectedMessage() {
        RestClient.Builder builder = RestClient.builder();
        SmsPortalSender sender = sender(builder, withSuccessBody(0));

        assertThatThrownBy(() -> sender.send("+27821234567", "Hello")).isInstanceOf(SmsSender.SmsException.class);
    }

    @Test
    void reportsBadCredentials() {
        RestClient.Builder builder = RestClient.builder();
        SmsPortalSender sender = sender(builder, withUnauthorizedRequest());

        assertThatThrownBy(() -> sender.send("+27821234567", "Hello")).isInstanceOf(SmsSender.SmsException.class);
    }

    private static org.springframework.test.web.client.ResponseCreator withSuccessBody(int messages) {
        return withSuccess("{\"statusCode\":200,\"errors\":[],\"sendResponse\":{\"messages\":" + messages + "}}",
                MediaType.APPLICATION_JSON);
    }

    private static SmsPortalSender sender(RestClient.Builder builder,
            org.springframework.test.web.client.ResponseCreator response) {
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://sms.test/v3/BulkMessages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.messages[0].destination").value("27821234567"))
                .andRespond(response);
        return new SmsPortalSender(builder, "https://sms.test", "id", "secret", null);
    }
}
