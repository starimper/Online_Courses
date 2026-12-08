package kz.kbtu.onlinecourses.payment.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class PaymentTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final Money PRICE = new Money(new BigDecimal("100.00"), "KZT");

    private Payment newPayment() {
        return Payment.startFor(UUID.randomUUID(), NOW);
    }

    private Payment readyToCharge() {
        Payment p = newPayment();
        p.recordIntent(UUID.randomUUID(), PRICE, "pm_test_ok");
        p.markSeatReserved();
        return p;
    }

    @Test
    void newPayment_isPendingWithoutFacts() {
        Payment p = newPayment();
        assertThat(p.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(p.isIntentReceived()).isFalse();
        assertThat(p.isSeatReserved()).isFalse();
        assertThat(p.canCharge()).isFalse();
    }

    @Test
    void seatFirstThenIntent_allowsCharge() {
        Payment p = newPayment();
        p.markSeatReserved();
        assertThat(p.canCharge()).isFalse();

        p.recordIntent(UUID.randomUUID(), PRICE, "pm_test_ok");
        assertThat(p.canCharge()).isTrue();
    }

    @Test
    void intentFirstThenSeat_allowsCharge() {
        Payment p = newPayment();
        p.recordIntent(UUID.randomUUID(), PRICE, "pm_test_ok");
        assertThat(p.canCharge()).isFalse();

        p.markSeatReserved();
        assertThat(p.canCharge()).isTrue();
    }

    @Test
    void approvedAttempt_completesPayment() {
        Payment p = readyToCharge();

        p.recordAttempt(AttemptOutcome.APPROVED, null, NOW);

        assertThat(p.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(p.attempts()).hasSize(1);
    }

    @Test
    void declinedAttempt_failsPayment() {
        Payment p = readyToCharge();

        p.recordAttempt(AttemptOutcome.DECLINED, "CARD_DECLINED", NOW);
        assertThat(p.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(p.lastErrorCode()).isEqualTo("CARD_DECLINED");
    }

    @Test
    void technicalError_keepsPending_andNextAttemptsIsNumberTwo() {
        Payment p = readyToCharge();

        p.recordAttempt(AttemptOutcome.TECHNICAL_ERROR, "PROVIDER_TIMEOUT", NOW);
        assertThat(p.status()).isEqualTo(PaymentStatus.PENDING);

        p.recordAttempt(AttemptOutcome.APPROVED, null, NOW);
        assertThat(p.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(p.attempts()).extracting(PaymentAttempt::attemptNo).containsExactly(1, 2);
    }

    @Test
    void attemptWhenNotReady_throws() {
        Payment p = newPayment();

        assertThatThrownBy(() -> p.recordAttempt(AttemptOutcome.APPROVED, null, NOW))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void failAfterTechnicalErrors_setsFailed() {
        Payment p = readyToCharge();
        p.recordAttempt(AttemptOutcome.TECHNICAL_ERROR, "PROVIDER_TIMEOUT", NOW);

        p.fail();

        assertThat(p.status()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void cancelPending_becomesCancelled() {
        Payment p = newPayment();

        assertThat(p.cancel()).isTrue();
        assertThat(p.status()).isEqualTo(PaymentStatus.CANCELLED);
    }

    @Test
    void cancel_twice_secondCallChangesNothing() {
        Payment p = newPayment();
        p.cancel();
        assertThat(p.cancel()).isFalse();
    }

    @Test
    void cancel_completed_isIgnored() {
        Payment p = readyToCharge();
        p.recordAttempt(AttemptOutcome.APPROVED, null, NOW);
        assertThat(p.cancel()).isFalse();
        assertThat(p.status()).isEqualTo(PaymentStatus.COMPLETED);
    }

    @Test
    void noChargeAfterCancel_evenWhenFactsArriveLater() {
        Payment p = newPayment();
        p.cancel();

        p.markSeatReserved();
        p.recordIntent(UUID.randomUUID(), PRICE, "pm_test_ok");
        assertThat(p.canCharge()).isFalse();
    }

    @Test
    void refund_completed_becomesRefunded() {
        Payment p = readyToCharge();
        p.recordAttempt(AttemptOutcome.APPROVED, null, NOW);

        p.refund("Student asked");

        assertThat(p.status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(p.refundReason()).isEqualTo("Student asked");
    }

    @Test
    void refund_notCompleted_throwsConflict() {
        Payment p = newPayment();

        assertThatThrownBy(() -> p.refund("any"))
                .isInstanceOf(PaymentConflictException.class);
    }

    @Test
    void duplicateIntent_isIgnored() {
        Payment p = newPayment();
        p.recordIntent(UUID.randomUUID(), PRICE, "pm_test_ok");

        p.recordIntent(UUID.randomUUID(), new Money(new BigDecimal("999.00"), "KZT"), "pm_test_declined");
        assertThat(p.money()).isEqualTo(PRICE);
        assertThat(p.paymentMethod()).isEqualTo("pm_test_ok");
    }

    @Test
    void money_negativeAmount_throws() {
        assertThatThrownBy(() -> new Money(new BigDecimal("-1"), "KZT"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}