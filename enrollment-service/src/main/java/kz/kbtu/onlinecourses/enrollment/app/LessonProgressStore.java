package kz.kbtu.onlinecourses.enrollment.app;

import java.util.List;
import java.util.UUID;

public interface LessonProgressStore {
    List<LessonProgressRecord> findByEnrollmentId(UUID enrollmentId);
    boolean exists(UUID enrollmentId, UUID lessonId);
    LessonProgressRecord save(LessonProgressRecord progress);
}
