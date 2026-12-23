package za.co.kasiconnect.common.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class TimeConfig {

    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Africa/Johannesburg");

    /** Used for opening hours. */
    @Bean
    Clock businessClock() {
        return Clock.system(BUSINESS_ZONE);
    }
}
