package kz.kbtu.onlinecourses.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.cors")
public record GatewayCorsProperties(String allowedOrigin) {
}
