package kz.kbtu.onlinecourses.enrollment.app;

import java.util.UUID;

public interface CatalogCoursePort {
    CatalogCourseSnapshot getPublishedCourse(UUID courseId);
}
