package kz.kbtu.onlinecourses.enrollment.app;

import java.util.UUID;
import java.util.List;

public interface CatalogCoursePort {
    CatalogCourseSnapshot getPublishedCourse(UUID courseId);
    default List<CatalogLessonSnapshot> getPublishedLessons(UUID courseId) { return List.of(); }
}
