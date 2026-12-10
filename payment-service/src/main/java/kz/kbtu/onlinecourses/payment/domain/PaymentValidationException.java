package kz.kbtu.onlinecourses.payment.domain;

public class PaymentValidationException extends RuntimeException {
    public PaymentValidationException(String message) {
        super(message);
    }
}
