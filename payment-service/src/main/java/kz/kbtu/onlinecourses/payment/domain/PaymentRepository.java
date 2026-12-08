package kz.kbtu.onlinecourses.payment.domain;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {
    Optional<Payment> findById(UUID id);
    Optional<Payment> findByEnrollmentId(UUID enrollmentId);
    Payment save(Payment payment);
}
