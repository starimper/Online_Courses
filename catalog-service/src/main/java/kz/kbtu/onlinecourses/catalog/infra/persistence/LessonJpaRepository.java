package kz.kbtu.onlinecourses.catalog.infra.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LessonJpaRepository extends JpaRepository<LessonEntity, UUID> {
    List<LessonEntity> findByCourse_IdOrderByPositionAsc(UUID courseId);

    long countByCourse_Id(UUID courseId);

    boolean existsByCourse_IdAndPosition(UUID courseId, int position);
}
