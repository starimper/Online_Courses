package kz.kbtu.onlinecourses.payment.domain;

import java.time.Instant;
import java.util.UUID;

public record PaymentAttempt(
        UUID id,
        int attemptNo,
        AttemptOutcome attemptOutcome,
        String errorCode,
        Instant createdAt
) {}