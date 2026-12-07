package kz.kbtu.onlinecourses.catalog.infra.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.catalog")
public record CatalogProperties(
        String gatewayBaseUrl,
        int kafkaPartitions,
        short kafkaReplicas,
        long kafkaRetryBackoffMs,
        long kafkaRetryMaxAttempts
) {
    public CatalogProperties {
        if (gatewayBaseUrl == null || gatewayBaseUrl.isBlank()) {
            gatewayBaseUrl = "http://localhost:8080";
        }
        if (kafkaPartitions <= 0) {
            kafkaPartitions = 3;
        }
        if (kafkaReplicas <= 0) {
            kafkaReplicas = 1;
        }
        if (kafkaRetryBackoffMs <= 0) {
            kafkaRetryBackoffMs = 1000L;
        }
        if (kafkaRetryMaxAttempts <= 0) {
            kafkaRetryMaxAttempts = 3L;
        }
    }
}
