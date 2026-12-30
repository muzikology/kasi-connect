package za.co.kasiconnect.discovery;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import za.co.kasiconnect.common.config.GeocodingProperties;

@Configuration(proxyBeanMethods = false)
class NominatimClientConfiguration {

    @Bean
    RestClient nominatimRestClient(GeocodingProperties properties) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(properties.nominatimBaseUrl())
                .defaultHeader("User-Agent", properties.userAgent())
                .build();
    }
}
