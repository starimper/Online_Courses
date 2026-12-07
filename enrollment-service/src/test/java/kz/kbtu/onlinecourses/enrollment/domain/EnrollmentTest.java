package kz.kbtu.onlinecourses.enrollment.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EnrollmentTest {
    private Enrollment pending() {
        return Enrollment.request(UUID.randomUUID(), UUID.randomUUID(), "Distributed Systems", UUID.randomUUID(),
                new BigDecimal("25000.00"), "KZT", "pm_test_ok", Instant.parse("2026-01-01T10:00:00Z"));
    }

    @Test
    void recordsEveryLegalTransitionAndMaintainsHistory() {
        Enrollment enrollment = pending();

        assertTrue(enrollment.confirm(Instant.parse("2026-01-01T10:01:00Z"), "PaymentCompleted"));
        enrollment.complete(Instant.parse("2026-01-02T10:00:00Z"), "COURSE_COMPLETED");

        assertEquals(EnrollmentStatus.COMPLETED, enrollment.status());
        assertEquals(3, enrollment.history().size());
        assertEquals(EnrollmentStatus.PENDING, enrollment.history().get(0).status());
        assertEquals(EnrollmentStatus.CONFIRMED, enrollment.history().get(1).status());
        assertEquals(EnrollmentStatus.COMPLETED, enrollment.history().get(2).status());
    }

    @Test
    void cancellationIsOnlyAllowedFromPendingOrConfirmedAndCannotBeRepeated() {
        Enrollment enrollment = pending();
        assertTrue(enrollment.cancel(CancellationReason.NO_SEATS, Instant.now(), "SeatRejected"));
        assertFalse(enrollment.cancel(CancellationReason.PAYMENT_FAILED, Instant.now(), "PaymentFailed"));
        assertFalse(enrollment.confirm(Instant.now(), "PaymentCompleted"));
        assertEquals(CancellationReason.NO_SEATS, enrollment.cancellationReason());
        assertEquals(2, enrollment.history().size());
    }

    @Test
    void completedEnrollmentCannotBeCancelled() {
        Enrollment enrollment = pending();
        assertTrue(enrollment.confirm(Instant.now(), "PaymentCompleted"));
        enrollment.complete(Instant.now(), "COURSE_COMPLETED");

        assertFalse(enrollment.cancel(CancellationReason.STUDENT_CANCELLED, Instant.now(), "STUDENT"));
        assertEquals(EnrollmentStatus.COMPLETED, enrollment.status());
    }

    @Test
    void onlyConfirmedEnrollmentCanComplete() {
        Enrollment enrollment = pending();
        assertThrows(IllegalStateException.class, () -> enrollment.complete(Instant.now(), "COURSE_COMPLETED"));
    }
}
