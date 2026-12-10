package kz.kbtu.onlinecourses.payment.web;

import kz.kbtu.onlinecourses.payment.domain.Payment;
import kz.kbtu.onlinecourses.payment.domain.PaymentAttempt;
import kz.kbtu.onlinecourses.payment.web.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class PaymentApiMapper {

    public PaymentResponse toResponse(Payment p) {
        return new PaymentResponse(p.id(), p.enrollmentId(), p.studentId(),
                p.money() == null ? null : p.money().amount(),
                p.money() == null ? null : p.money().currency(),
                p.paymentMethod(), p.status(), p.refundReason(), p.createdAt());
    }

    public PaymentAttemptResponse toResponse(PaymentAttempt a) {
        return new PaymentAttemptResponse(a.attemptNo(), a.outcome(), a.errorCode(), a.createdAt());
    }

    public PagedResponse<PaymentResponse> toPage(Page<Payment> page) {
        return new PagedResponse<>(page.map(this::toResponse).getContent(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}