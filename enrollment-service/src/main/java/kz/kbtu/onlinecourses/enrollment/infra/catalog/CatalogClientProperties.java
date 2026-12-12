package kz.kbtu.onlinecourses.enrollment.infra.catalog;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "catalog")
public record CatalogClientProperties(String baseUrl, Duration connectTimeout, Duration readTimeout,
                                      Duration cacheTtl, Duration breakerOpenWait) {
    public CatalogClientProperties {
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "http://catalog-service:8083";
        if (connectTimeout == null) connectTimeout = Duration.ofSeconds(1);
        if (readTimeout == null) readTimeout = Duration.ofSeconds(2);
        if (cacheTtl == null) cacheTtl = Duration.ofMinutes(10);
        if (breakerOpenWait == null) breakerOpenWait = Duration.ofSeconds(10);
    }
}
