package za.co.kasiconnect.common.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app")
public record AppProperties(
        String secret,
        String adminPhone,
        @DefaultValue Otp otp,
        @DefaultValue Sms sms,
        @DefaultValue Storage storage,
        @DefaultValue Cors cors) {

    public record Otp(
            @DefaultValue("60") int resendSeconds,
            @DefaultValue("5") int phoneLimitPerHour,
            @DefaultValue("10") int deviceLimitPerHour,
            @DefaultValue("20") int ipLimitPerHour) {
    }

    public record Sms(String provider, String clientId, String apiSecret,
            @DefaultValue("target/dev-sms-outbox.txt") String devOutbox) {
    }

    public record Storage(String provider, @DefaultValue("target/dev-storage") String localDir, String bucket,
            @DefaultValue("af-south-1") String region, String endpoint, String accessKey, String secretKey) {
    }

    public record Cors(@DefaultValue List<String> allowedOriginPatterns) {
    }
}
