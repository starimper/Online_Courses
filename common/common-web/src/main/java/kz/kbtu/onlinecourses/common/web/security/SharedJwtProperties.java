package kz.kbtu.onlinecourses.common.web.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record SharedJwtProperties(String issuer) {
    public SharedJwtProperties {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException("JWT issuer must not be blank");
        }
    }
}
