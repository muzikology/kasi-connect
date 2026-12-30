package za.co.kasiconnect.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.geocoding")
public record GeocodingProperties(String nominatimBaseUrl, String userAgent) {
}
