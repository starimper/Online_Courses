package kz.kbtu.onlinecourses.payment.infra.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID>, JpaSpecificationExecutor<PaymentEntity> {

    @EntityGraph(attributePaths = "attempts")
    Optional<PaymentEntity> findWithAttemptsById(UUID id);

    @EntityGraph(attributePaths = "attempts")
    Optional<PaymentEntity> findWithAttemptsByEnrollmentId(UUID enrollmentId);

    Page<PaymentEntity> findByStudentId(UUID studentId, Pageable pageable);
}
