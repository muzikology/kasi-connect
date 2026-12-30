package za.co.kasiconnect.common.security;

import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import za.co.kasiconnect.common.config.AppProperties;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors,
            @Value("${springdoc.api-docs.enabled:false}") boolean apiDocs) {
        AuthenticationEntryPoint unauthenticated = (request, response, ex) ->
                errors.resolveException(request, response, null, ex);
        AccessDeniedHandler forbidden = (request, response, ex) ->
                errors.resolveException(request, response, null, ex);

        return http
                // Bearer tokens only; with no cookies there is nothing for CSRF to forge.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> {
                    requests.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
                    requests.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
                    if (apiDocs) {
                        requests.requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/swagger-ui.html", "/swagger-ui/**").permitAll();
                    }
                    requests.requestMatchers("/api/v1/auth/**").permitAll();
                    requests.requestMatchers(HttpMethod.GET, "/api/v1/categories", "/api/v1/areas", "/api/v1/legal",
                            "/api/v1/search/**", "/api/v1/businesses/*", "/api/v1/photos/*").permitAll();
                    requests.requestMatchers(HttpMethod.POST, "/api/v1/geocoding/search",
                            "/api/v1/businesses/*/reports").permitAll();
                    requests.requestMatchers("/api/v1/admin/mfa/**").hasRole("ADMIN");
                    requests.requestMatchers("/api/v1/admin/**").hasAuthority("VERIFIED_ADMIN");
                    requests.requestMatchers("/api/v1/agent/**").hasRole("AGENT");
                    requests.requestMatchers("/api/v1/me", "/api/v1/me/**", "/api/v1/my/**").authenticated();
                    requests.anyRequest().denyAll();
                })
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(authorities()))
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(forbidden))
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(AppProperties properties) {
        var source = new UrlBasedCorsConfigurationSource();
        List<String> origins = properties.cors().allowedOriginPatterns();
        if (!origins.isEmpty()) {
            var cors = new CorsConfiguration();
            cors.setAllowedOriginPatterns(origins);
            cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
            cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
            source.registerCorsConfiguration("/api/**", cors);
        }
        return source;
    }

    private static JwtAuthenticationConverter authorities() {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::authoritiesOf);
        return converter;
    }

    private static List<GrantedAuthority> authoritiesOf(Jwt jwt) {
        CurrentUser user = CurrentUser.from(jwt);
        List<GrantedAuthority> granted = new ArrayList<>();
        user.roles().forEach(role -> granted.add(new SimpleGrantedAuthority("ROLE_" + role)));
        if (user.isVerifiedAdmin()) {
            granted.add(new SimpleGrantedAuthority("VERIFIED_ADMIN"));
        }
        return granted;
    }
}
