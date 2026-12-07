package kz.kbtu.onlinecourses.common.events;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentCompletedPayload(UUID paymentId, BigDecimal amount, String currency) { }
