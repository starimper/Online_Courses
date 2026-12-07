package kz.kbtu.onlinecourses.common.events;

import java.util.UUID;

public record PaymentRefundedPayload(UUID paymentId, String reason) { }
