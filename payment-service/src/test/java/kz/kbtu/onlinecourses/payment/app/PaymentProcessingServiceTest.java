package kz.kbtu.onlinecourses.payment.app;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import kz.kbtu.onlinecourses.common.events.EnrollmentRequestedPayload;
import kz.kbtu.onlinecourses.payment.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PaymentProcessingServiceTest {

    private static final UUID ENROLLMENT = UUID.randomUUID();
    private static final UUID CORRELATION = UUID.randomUUID();

    private PaymentRepository payments;
    private PaymentProvider provider;
    private PaymentEventPublisher publisher;
    private SimpleMeterRegistry meters;
    private PaymentProcessingService service;

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepository.class);
        provider = mock(PaymentProvider.class);
        publisher = mock(PaymentEventPublisher.class);
        meters = new SimpleMeterRegistry();
        PaymentProperties props = new PaymentProperties("stub", 2, new PaymentProperties.Simulated(0, 0.0));
        service = new PaymentProcessingService(payments, provider, publisher, props, meters);
    }

    private EnrollmentRequestedPayload request(String method) {
        return new EnrollmentRequestedPayload(UUID.randomUUID(), UUID.randomUUID(), "Java Basics",
                UUID.randomUUID(), new BigDecimal("100.00"), "KZT", method);
    }

    private Payment savedPayment() {
        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(payments, atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    private Payment withSeatOnly() {
        Payment p = Payment.startFor(ENROLLMENT, Instant.now());
        p.markSeatReserved();
        return p;
    }

    @Test
    void seatFirst_waitsForIntent_doesNotCharge() {
        when(payments.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.empty());

        service.onSeatReserved(ENROLLMENT, CORRELATION);

        verifyNoInteractions(provider, publisher);
        assertThat(savedPayment().isSeatReserved()).isTrue();
    }

    @Test
    void intentAfterSeat_chargesAndPublishesCompleted() {
        when(payments.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.of(withSeatOnly()));
        when(provider.charge(any(), any(), eq("pm_test_ok"), eq(1))).thenReturn(ChargeResult.approved());

        service.onEnrollmentRequested(ENROLLMENT, request("pm_test_ok"), CORRELATION);

        Payment saved = savedPayment();
        assertThat(saved.status()).isEqualTo(PaymentStatus.COMPLETED);
        verify(publisher).paymentCompleted(saved, CORRELATION);
        assertThat(meters.counter("payments_total", "outcome", "completed").count()).isEqualTo(1.0);
    }

    @Test
    void declined_publishesFailed() {
        when(payments.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.of(withSeatOnly()));
        when(provider.charge(any(), any(), any(), anyInt())).thenReturn(ChargeResult.declined("CARD_DECLINED"));

        service.onEnrollmentRequested(ENROLLMENT, request("pm_test_declined"), CORRELATION);

        Payment saved = savedPayment();
        assertThat(saved.status()).isEqualTo(PaymentStatus.FAILED);
        verify(publisher).paymentFailed(saved, CORRELATION);
        verify(provider, times(1)).charge(any(), any(), any(), anyInt());
    }

    @Test
    void flaky_secondAttemptSucceeds() {
        when(payments.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.of(withSeatOnly()));
        when(provider.charge(any(), any(), any(), eq(1))).thenReturn(ChargeResult.technicalError("PROVIDER_TIMEOUT"));
        when(provider.charge(any(), any(), any(), eq(2))).thenReturn(ChargeResult.approved());

        service.onEnrollmentRequested(ENROLLMENT, request("pm_test_flaky"), CORRELATION);

        Payment saved = savedPayment();
        assertThat(saved.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(saved.attempts()).hasSize(2);
    }

    @Test
    void onlyTechnicalErrors_failsAfterMaxAttempts() {
        when(payments.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.of(withSeatOnly()));
        when(provider.charge(any(), any(), any(), anyInt())).thenReturn(ChargeResult.technicalError("PROVIDER_TIMEOUT"));

        service.onEnrollmentRequested(ENROLLMENT, request("pm_test_ok"), CORRELATION);

        verify(provider, times(2)).charge(any(), any(), any(), anyInt());
        assertThat(savedPayment().status()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void seatRejected_cancelsWithoutCharge() {
        when(payments.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.empty());

        service.onSeatRejected(ENROLLMENT);

        verify(payments).lockByEnrollmentId(ENROLLMENT);
        assertThat(savedPayment().status()).isEqualTo(PaymentStatus.CANCELLED);
        verifyNoInteractions(provider, publisher);
    }

    @Test
    void cancelAfterCompleted_refundsAndPublishes() {
        Payment completed = withSeatOnly();
        completed.recordIntent(UUID.randomUUID(), new Money(new BigDecimal("100.00"), "KZT"), "pm_test_ok");
        completed.recordAttempt(AttemptOutcome.APPROVED, null, Instant.now());
        when(payments.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.of(completed));

        service.onEnrollmentCancelled(ENROLLMENT, "STUDENT_CANCELLED", CORRELATION);

        assertThat(completed.status()).isEqualTo(PaymentStatus.REFUNDED);
        verify(publisher).paymentRefunded(completed, CORRELATION);
    }

    @Test
    void adminRefund_ofPending_throwsConflict() {
        Payment pending = Payment.startFor(ENROLLMENT, Instant.now());
        when(payments.findById(pending.id())).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.refund(pending.id(), "reason", CORRELATION))
                .isInstanceOf(PaymentConflictException.class);
        verify(publisher, never()).paymentRefunded(any(), any());
    }
}
