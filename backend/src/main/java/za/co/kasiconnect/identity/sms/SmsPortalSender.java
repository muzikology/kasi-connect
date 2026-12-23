package za.co.kasiconnect.identity.sms;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** SMSPortal REST v3: https://docs.smsportal.com/reference/bulkmessages_postv3 */
public class SmsPortalSender implements SmsSender {

    record Response(List<Object> errors, SendResponse sendResponse) {
    }

    record SendResponse(int messages) {
    }

    private final RestClient client;

    public SmsPortalSender(RestClient.Builder builder, String baseUrl, String clientId, String apiSecret,
            ClientHttpRequestFactory factory) {
        if (factory != null) {
            builder.requestFactory(factory);
        }
        this.client = builder.baseUrl(baseUrl)
                .defaultHeaders(headers -> headers.setBasicAuth(clientId, apiSecret, StandardCharsets.UTF_8))
                .build();
    }

    static ClientHttpRequestFactory timeouts() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        return factory;
    }

    @Override
    public void send(String phone, String message) {
        Response response;
        try {
            response = client.post()
                    .uri("/v3/BulkMessages")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("messages", List.of(Map.of("destination", phone.substring(1), "content", message))))
                    .retrieve()
                    .body(Response.class);
        } catch (RestClientException e) {
            // The cause is dropped: provider error bodies can echo the number and message.
            throw new SmsException("SMSPortal request failed: " + e.getClass().getSimpleName(), null);
        }
        if (response == null || response.sendResponse() == null || response.sendResponse().messages() < 1) {
            throw new SmsException("SMSPortal did not accept the message.", null);
        }
    }
}
