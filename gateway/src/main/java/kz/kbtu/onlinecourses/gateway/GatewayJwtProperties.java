package kz.kbtu.onlinecourses.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record GatewayJwtProperties(
        String secret,
        String issuer
) {
}
