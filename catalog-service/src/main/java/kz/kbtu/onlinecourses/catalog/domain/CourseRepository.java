package kz.kbtu.onlinecourses.catalog.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseRepository {
    Course save(Course course);

    Optional<Course> findById(UUID id);

    Optional<Course> findPublishedById(UUID id);

    Page<CourseSummary> searchPublished(String query, UUID teacherId, BigDecimal maxPrice, Pageable pageable);

    Page<CourseSummary> findByTeacherId(UUID teacherId, Pageable pageable);

    Lesson saveLesson(Lesson lesson);

    List<Lesson> findLessonsByCourseId(UUID courseId);

    long countLessonsByCourseId(UUID courseId);

    boolean existsLessonPosition(UUID courseId, int position);
}
