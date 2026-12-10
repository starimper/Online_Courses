package kz.kbtu.onlinecourses.payment.web.dto;

import kz.kbtu.onlinecourses.payment.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID id, UUID enrollmentId, UUID studentId, BigDecimal amount,
        String currency, String paymentMethod, PaymentStatus status,
        String refundReason, Instant createdAt) {}