package kz.kbtu.onlinecourses.common.events;

import java.util.UUID;

public record PaymentFailedPayload(UUID paymentId, String failureCode) { }
