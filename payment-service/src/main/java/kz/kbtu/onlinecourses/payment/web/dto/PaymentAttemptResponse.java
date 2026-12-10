package kz.kbtu.onlinecourses.payment.web.dto;

import kz.kbtu.onlinecourses.payment.domain.AttemptOutcome;

import java.time.Instant;

public record PaymentAttemptResponse(int attemptNo, AttemptOutcome outcome, String errorCode, Instant createdAt) {}