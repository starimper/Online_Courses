package kz.kbtu.onlinecourses.payment.app;

import kz.kbtu.onlinecourses.payment.domain.Payment;

import java.util.UUID;

public interface PaymentEventPublisher {
    void paymentCompleted(Payment payment, UUID correlationId);
    void paymentFailed(Payment payment, UUID correlationId);
    void paymentRefunded(Payment payment, UUID correlationId);
}