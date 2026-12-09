package kz.kbtu.onlinecourses.payment.infra.kafka;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "payment.kafka")
public record PaymentKafkaProperties(
        @Min(1) int partitions,
        @Min(1) int replicas,
        @Min(0) long retryBackoffMs,
        @Min(1) int retryMaxAttempts
) {}
