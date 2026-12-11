package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LessonProgressRepository extends JpaRepository<LessonProgressJpaEntity, UUID> {
    List<LessonProgressJpaEntity> findByEnrollmentIdOrderByCompletedAtAsc(UUID enrollmentId);
    boolean existsByEnrollmentIdAndLessonId(UUID enrollmentId, UUID lessonId);
}
