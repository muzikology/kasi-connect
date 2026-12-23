package za.co.kasiconnect.identity.sms;

import java.nio.file.Path;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.client.RestClient;

import za.co.kasiconnect.common.config.AppProperties;

@Configuration(proxyBeanMethods = false)
public class SmsConfig {

    @Bean
    SmsSender smsSender(AppProperties properties, Environment environment) {
        AppProperties.Sms sms = properties.sms();
        if ("smsportal".equals(sms.provider())) {
            if (isBlank(sms.clientId()) || isBlank(sms.apiSecret())) {
                throw new IllegalStateException("SMSPORTAL_CLIENT_ID and SMSPORTAL_API_SECRET are required.");
            }
            return new SmsPortalSender(RestClient.builder(), "https://rest.smsportal.com", sms.clientId(),
                    sms.apiSecret(), SmsPortalSender.timeouts());
        }
        if ("dev".equals(sms.provider()) && environment.acceptsProfiles(Profiles.of("dev", "test"))) {
            return new DevOutboxSmsSender(Path.of(sms.devOutbox()));
        }
        throw new IllegalStateException("No SMS provider configured. Set SMS_PROVIDER=smsportal.");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
