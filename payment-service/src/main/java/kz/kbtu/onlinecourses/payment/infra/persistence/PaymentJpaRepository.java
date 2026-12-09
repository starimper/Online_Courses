package kz.kbtu.onlinecourses.payment.infra.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    @EntityGraph(attributePaths = "attempts")
    Optional<PaymentEntity> findWithAttemptsById(UUID id);

    @EntityGraph(attributePaths = "attempts")
    Optional<PaymentEntity> findWithAttemptsByEnrollmentId(UUID enrollmentId);
}
