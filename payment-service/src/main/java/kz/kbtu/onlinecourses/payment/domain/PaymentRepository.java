package kz.kbtu.onlinecourses.payment.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {
    Optional<Payment> findById(UUID id);
    Optional<Payment> findByEnrollmentId(UUID enrollmentId);
    Payment save(Payment payment);
    Page<Payment> findByStudentId(UUID studentId, Pageable pageable);
    Page<Payment> search(PaymentFilter filter, Pageable pageable);
}
