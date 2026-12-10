package kz.kbtu.onlinecourses.payment.infra.config;

import kz.kbtu.onlinecourses.common.web.security.IdentityJwtAuthoritiesConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class PaymentSecurityConfig {

    @Bean
    SecurityFilterChain paymentSecurity(HttpSecurity http, JwtAuthenticationConverter paymentJwtConverter)
            throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(paymentJwtConverter)))
                .build();
    }

    @Bean
    JwtAuthenticationConverter paymentJwtConverter() {
        IdentityJwtAuthoritiesConverter roles = new IdentityJwtAuthoritiesConverter();
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            try {
                return roles.convert(jwt);
            } catch (JwtException e) {
                throw new OAuth2AuthenticationException(
                        new OAuth2Error("invalid_token", "JWT roles claim is invalid", null), e);
            }
        });
        return converter;
    }
}