package kz.kbtu.onlinecourses.payment.domain;

import java.time.Instant;
import java.util.UUID;

public record PaymentFilter(
        PaymentStatus status, UUID studentId, UUID enrollmentId, Instant from, Instant to
) {}