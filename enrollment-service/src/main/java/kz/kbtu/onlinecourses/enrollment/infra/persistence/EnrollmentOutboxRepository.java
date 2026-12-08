package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface EnrollmentOutboxRepository extends JpaRepository<EnrollmentOutboxJpaEntity, UUID> {
    @Query(value = "select o.* from enrollment_outbox o " +
            "where o.published_at is null " +
            "and not exists (select 1 from enrollment_outbox earlier where earlier.message_key = o.message_key " +
            "and earlier.published_at is null and (earlier.created_at < o.created_at " +
            "or (earlier.created_at = o.created_at and earlier.id < o.id))) " +
            "order by o.created_at, o.id limit :batchSize for update of o skip locked", nativeQuery = true)
    List<EnrollmentOutboxJpaEntity> lockUnpublished(@Param("batchSize") int batchSize);
}
