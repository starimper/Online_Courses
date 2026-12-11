package kz.kbtu.onlinecourses.enrollment.app;

import java.time.Instant;
import java.util.UUID;

public record LessonProgressRecord(UUID enrollmentId, UUID lessonId, Instant completedAt) { }
