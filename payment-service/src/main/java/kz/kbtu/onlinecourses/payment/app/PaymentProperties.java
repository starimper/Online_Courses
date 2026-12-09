package kz.kbtu.onlinecourses.payment.app;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "payment")
public record PaymentProperties(
        @NotBlank String provider,
        @Min(1) @Max(5) int maxAttempts,
        @Valid @NotNull Simulated simulated) {

    public record Simulated(@Min(0) int maxLatencyMs,
                            @DecimalMin("0.0") @DecimalMax("1.0") double errorRate) { }
}