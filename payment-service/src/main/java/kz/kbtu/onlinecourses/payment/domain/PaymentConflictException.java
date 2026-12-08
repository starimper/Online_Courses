package kz.kbtu.onlinecourses.payment.domain;

public class PaymentConflictException extends RuntimeException {
    public PaymentConflictException(String message) {
        super(message);
    }
}
