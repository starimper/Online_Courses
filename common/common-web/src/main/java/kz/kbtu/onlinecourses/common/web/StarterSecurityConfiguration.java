package kz.kbtu.onlinecourses.common.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Temporary fail-closed policy for the empty skeleton. A replaces it with JWT rules. */
@Configuration
public class StarterSecurityConfiguration {
    @Bean
    SecurityFilterChain starterServiceSecurity(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus", "/v3/api-docs/**",
                                "/swagger-ui.html", "/swagger-ui/**", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/courses/mine").denyAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/courses", "/api/v1/courses/{id}",
                                "/api/v1/courses/{id}/lessons").permitAll()
                        .anyRequest().denyAll())
                .build();
    }
}
