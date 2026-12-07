package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.util.List;

public interface SpringEnrollmentJpaRepository extends JpaRepository<EnrollmentJpaEntity, UUID>,
        JpaSpecificationExecutor<EnrollmentJpaEntity> {
    @EntityGraph(attributePaths = "history")
    Optional<EnrollmentJpaEntity> findWithHistoryById(UUID id);

    @EntityGraph(attributePaths = "history")
    @Query("select distinct e from EnrollmentJpaEntity e join e.history h where e.status = kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus.PENDING and h.source = 'REQUESTED' and h.occurredAt <= :cutoff")
    List<EnrollmentJpaEntity> findStalePending(@Param("cutoff") Instant cutoff);
}
