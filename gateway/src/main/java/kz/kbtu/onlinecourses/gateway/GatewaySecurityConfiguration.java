package kz.kbtu.onlinecourses.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/** Temporary fail-closed policy; A replaces it with the agreed JWT and public-route rules. */
@Configuration
public class GatewaySecurityConfiguration {
    @Bean
    SecurityWebFilterChain gatewaySecurity(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(auth -> auth
                        .pathMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus", "/swagger-ui.html",
                                "/swagger-ui/**", "/webjars/**", "/identity/v3/api-docs",
                                "/enrollment/v3/api-docs", "/catalog/v3/api-docs", "/payment/v3/api-docs",
                                "/prometheus/**")
                        .permitAll()
                        .anyExchange().denyAll())
                .build();
    }
}
