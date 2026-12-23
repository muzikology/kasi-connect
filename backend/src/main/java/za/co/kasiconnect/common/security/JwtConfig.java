package za.co.kasiconnect.common.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration(proxyBeanMethods = false)
public class JwtConfig {

    public static final String ISSUER = "kasiconnect";

    @Bean
    JwtEncoder jwtEncoder(Secrets secrets) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secrets.jwtKey()));
    }

    @Bean
    JwtDecoder jwtDecoder(Secrets secrets) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secrets.jwtKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }
}
