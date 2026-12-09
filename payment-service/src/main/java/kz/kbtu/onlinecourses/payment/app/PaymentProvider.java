package kz.kbtu.onlinecourses.payment.app;

import kz.kbtu.onlinecourses.payment.domain.Money;

import java.util.UUID;

public interface PaymentProvider {
    ChargeResult charge(UUID paymentId, Money money, String paymentMethod, int attemptNo);
}
