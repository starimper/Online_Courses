package kz.kbtu.onlinecourses.enrollment.app;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.enrollment")
public record EnrollmentTimingProperties(Duration pendingTimeout) {
    public EnrollmentTimingProperties {
        if (pendingTimeout == null || pendingTimeout.isNegative() || pendingTimeout.isZero()) {
            pendingTimeout = Duration.ofMinutes(5);
        }
    }
}
