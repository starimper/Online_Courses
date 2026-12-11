package kz.kbtu.onlinecourses.payment.app;

import io.micrometer.core.instrument.MeterRegistry;
import kz.kbtu.onlinecourses.common.events.EnrollmentRequestedPayload;
import kz.kbtu.onlinecourses.payment.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class PaymentProcessingService {

    private static final Logger log = LoggerFactory.getLogger(PaymentProcessingService.class);
    private static final String DEFAULT_CANCEL_REASON = "ENROLLMENT_CANCELLED";

    private final PaymentRepository payments;
    private final PaymentProvider provider;
    private final PaymentEventPublisher publisher;
    private final PaymentProperties properties;
    private final MeterRegistry meterRegistry;

    public PaymentProcessingService(PaymentRepository payments, PaymentProvider provider,
                                    PaymentEventPublisher publisher, PaymentProperties properties,
                                    MeterRegistry meterRegistry) {
        this.payments = payments;
        this.provider = provider;
        this.publisher = publisher;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
    }

    @Transactional
    public void onEnrollmentRequested(UUID enrollmentId, EnrollmentRequestedPayload event, UUID correlationId) {
        Payment payment = findOrStart(enrollmentId);
        payment.recordIntent(event.studentId(), new Money(event.amount(), event.currency()), event.paymentMethod());
        tryCharge(payment, correlationId);
        payments.save(payment);
    }

    @Transactional
    public void onSeatReserved(UUID enrollmentId, UUID correlationId) {
        Payment payment = findOrStart(enrollmentId);
        payment.markSeatReserved();
        tryCharge(payment, correlationId);
        payments.save(payment);
    }

    @Transactional
    public void onSeatRejected(UUID enrollmentId) {
        Payment payment = findOrStart(enrollmentId);
        if (payment.cancel()) {
            count("cancelled");
            log.info("Payment {} cancelled: no seat for enrollment {}", payment.id(), enrollmentId);
        }
        payments.save(payment);
    }

    @Transactional
    public void onEnrollmentCancelled(UUID enrollmentId, String reason, UUID correlationId) {
        Payment payment = findOrStart(enrollmentId);
        if (payment.status() == PaymentStatus.COMPLETED) {
            payment.refund(reason == null || reason.isBlank() ? DEFAULT_CANCEL_REASON : reason);
            publisher.paymentRefunded(payment, correlationId);
            count("refunded");
        } else if (payment.cancel()) {
            count("cancelled");
        }
        payments.save(payment);
    }

    @Transactional
    public void refund(UUID paymentId, String reason, UUID correlationId) {
        Payment payment = payments.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment " + paymentId + " not found"));
        payment.refund(reason);
        payments.save(payment);
        publisher.paymentRefunded(payment, correlationId);
        count("refunded");
    }

    private void tryCharge(Payment payment, UUID correlationId) {
        if (!payment.canCharge()) {
            return;
        }
        for (int attempt = 1; attempt <= properties.maxAttempts() && payment.canCharge(); attempt++) {
            ChargeResult result = provider.charge(payment.id(), payment.money(), payment.paymentMethod(), attempt);
            payment.recordAttempt(result.outcome(), result.errorCode(), Instant.now());
        }
        if (payment.canCharge()) {
            payment.fail();
        }

        if (payment.status() == PaymentStatus.COMPLETED) {
            publisher.paymentCompleted(payment, correlationId);
            count("completed");
        } else if (payment.status() == PaymentStatus.FAILED) {
            publisher.paymentFailed(payment, correlationId);
            count("failed");
        }
        log.info("Payment {} for enrollment {} -> {}", payment.id(), payment.enrollmentId(), payment.status());
    }

    private Payment findOrStart(UUID enrollmentId) {
        payments.lockByEnrollmentId(enrollmentId);
        return payments.findByEnrollmentId(enrollmentId)
                .orElseGet(() -> Payment.startFor(enrollmentId, Instant.now()));
    }

    private void count(String outcome) {
        meterRegistry.counter("payments_total", "outcome", outcome).increment();
    }
}
