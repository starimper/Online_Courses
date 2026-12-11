package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CertificateRepository extends JpaRepository<CertificateJpaEntity, UUID> {
    Optional<CertificateJpaEntity> findByEnrollmentId(UUID enrollmentId);
    List<CertificateJpaEntity> findByStudentIdOrderByIssuedAtDesc(UUID studentId);
}
