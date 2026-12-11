package kz.kbtu.onlinecourses.gateway;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebFluxSecurity
@EnableConfigurationProperties({GatewayCorsProperties.class, GatewayJwtProperties.class})
public class GatewaySecurityConfiguration {
    private static final Map<String, String> ROLE_AUTHORITIES = Map.of(
            "STUDENT", "ROLE_STUDENT",
            "TEACHER", "ROLE_TEACHER",
            "ADMIN", "ROLE_ADMIN"
    );

    @Bean
    SecurityWebFilterChain gatewaySecurity(
            ServerHttpSecurity http,
            CorsConfigurationSource corsConfigurationSource,
            ReactiveJwtDecoder jwtDecoder
    ) {
        ReactiveJwtAuthenticationConverterAdapter authenticationConverter =
                new ReactiveJwtAuthenticationConverterAdapter(jwtAuthenticationConverter());

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .authorizeExchange(auth -> auth
                        .pathMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus",
                                "/swagger-ui.html", "/swagger-ui/**", "/webjars/**", "/v3/api-docs/**",
                                "/identity/v3/api-docs", "/enrollment/v3/api-docs",
                                "/catalog/v3/api-docs", "/payment/v3/api-docs",
                                "/prometheus/**")
                        .permitAll()
                        .pathMatchers(HttpMethod.POST,
                                "/api/v1/auth/register",
                                "/api/v1/auth/login")
                        .permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/courses/mine")
                        .authenticated()
                        .pathMatchers(HttpMethod.GET, "/api/v1/courses", "/api/v1/courses/{id}",
                                "/api/v1/courses/{id}/lessons")
                        .permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwtDecoder(jwtDecoder)
                                .jwtAuthenticationConverter(authenticationConverter)))
                .build();
    }

    @Bean
    ReactiveJwtDecoder jwtDecoder(GatewayJwtProperties properties) {
        byte[] secretBytes = validateSecret(properties.secret());

        if (properties.issuer() == null || properties.issuer().isBlank()) {
            throw new IllegalStateException("JWT issuer must not be blank");
        }

        SecretKey secretKey = new SecretKeySpec(secretBytes, "HmacSHA256");
        NimbusReactiveJwtDecoder reactiveDecoder = NimbusReactiveJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        reactiveDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()),
                requiredIdentityTimeClaims(),
                requiredIdentityClaims()
        ));
        return reactiveDecoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter authenticationConverter = new JwtAuthenticationConverter();
        authenticationConverter.setJwtGrantedAuthoritiesConverter(this::convertIdentityRoles);
        return authenticationConverter;
    }

    private Collection<GrantedAuthority> convertIdentityRoles(Jwt jwt) {
        Object rolesClaim = jwt.getClaims().get("roles");
        if (rolesClaim == null) {
            throw invalidRolesClaim();
        }
        if (!(rolesClaim instanceof Collection<?> roles)) {
            throw invalidRolesClaim();
        }
        if (roles.isEmpty()) {
            throw invalidRolesClaim();
        }

        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        for (Object role : roles) {
            if (!(role instanceof String roleName) || roleName.isBlank()) {
                throw invalidRolesClaim();
            }

            String authority = ROLE_AUTHORITIES.get(roleName);
            if (authority == null) {
                throw invalidRolesClaim();
            }
            authorities.add(new SimpleGrantedAuthority(authority));
        }
        return Set.copyOf(authorities);
    }

    private OAuth2AuthenticationException invalidRolesClaim() {
        return new OAuth2AuthenticationException(
                new OAuth2Error("invalid_token", "JWT roles claim is invalid", null)
        );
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

    private OAuth2TokenValidator<Jwt> requiredIdentityClaims() {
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

    private byte[] validateSecret(String secret) {
        if (secret == null) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 UTF-8 bytes");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 UTF-8 bytes");
        }
        return secretBytes;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(GatewayCorsProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        String origin = (properties.allowedOrigin() == null || properties.allowedOrigin().isBlank())
                ? "http://localhost:3000"
                : properties.allowedOrigin();
        config.setAllowedOrigins(List.of(origin));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Correlation-Id"));
        config.setExposedHeaders(List.of("X-Correlation-Id", "Location"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
