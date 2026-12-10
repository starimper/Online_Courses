package kz.kbtu.onlinecourses.common.web.security;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

@AutoConfiguration
@EnableConfigurationProperties(SharedJwtProperties.class)
public class SharedJwtSecurityAutoConfiguration {

    @Bean("sharedJwtSecretKey")
    SecretKey sharedJwtSecretKey(@Value("${JWT_SECRET}") String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must not be blank");
        }

        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 UTF-8 bytes");
        }
        return new SecretKeySpec(secretBytes, "HmacSHA256");
    }

    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    JwtDecoder sharedJwtDecoder(
            SharedJwtProperties properties,
            @Qualifier("sharedJwtSecretKey") SecretKey secretKey
    ) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()),
                requiredIdentityTimeClaims(),
                requiredUuidSubject(),
                requiredUsername()
        ));
        return decoder;
    }

    @Bean
    @ConditionalOnMissingBean(IdentityJwtAuthoritiesConverter.class)
    IdentityJwtAuthoritiesConverter sharedJwtAuthoritiesConverter() {
        return new IdentityJwtAuthoritiesConverter();
    }

    @Bean
    @ConditionalOnMissingBean(JwtAuthenticationConverter.class)
    JwtAuthenticationConverter sharedJwtAuthenticationConverter(
            IdentityJwtAuthoritiesConverter authoritiesConverter
    ) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            try {
                return authoritiesConverter.convert(jwt);
            } catch (JwtException exception) {
                throw new OAuth2AuthenticationException(
                        new OAuth2Error("invalid_token", "JWT roles claim is invalid", null),
                        exception
                );
            }
        });
        return converter;
    }

    private OAuth2TokenValidator<Jwt> requiredIdentityTimeClaims() {
        return jwt -> {
            if (jwt.getExpiresAt() == null) {
                return invalidToken("JWT expiration claim is required");
            }
            if (jwt.getIssuedAt() == null) {
                return invalidToken("JWT issued-at claim is required");
            }
            if (jwt.getIssuedAt().isAfter(Instant.now().plusSeconds(60))) {
                return invalidToken("JWT issued-at claim must not be in the future");
            }
            return OAuth2TokenValidatorResult.success();
        };
    }

    private OAuth2TokenValidator<Jwt> requiredUuidSubject() {
        return jwt -> {
            String subject = jwt.getSubject();
            if (subject == null || subject.isBlank()) {
                return invalidToken("JWT subject is required");
            }

            try {
                if (!UUID.fromString(subject).toString().equalsIgnoreCase(subject)) {
                    return invalidToken("JWT subject must be a UUID");
                }
            } catch (IllegalArgumentException exception) {
                return invalidToken("JWT subject must be a UUID");
            }

            return OAuth2TokenValidatorResult.success();
        };
    }

    private OAuth2TokenValidator<Jwt> requiredUsername() {
        return jwt -> {
            Object username = jwt.getClaims().get("username");
            if (!(username instanceof String value) || value.isBlank()) {
                return invalidToken("JWT username claim is required");
            }
            return OAuth2TokenValidatorResult.success();
        };
    }

    private OAuth2TokenValidatorResult invalidToken(String description) {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", description, null)
        );
    }
}
