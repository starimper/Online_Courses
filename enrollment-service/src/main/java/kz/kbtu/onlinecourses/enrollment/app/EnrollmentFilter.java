package kz.kbtu.onlinecourses.enrollment.app;

import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus;

import java.time.Instant;
import java.util.UUID;

public record EnrollmentFilter(UUID studentId, UUID teacherId, UUID courseId, EnrollmentStatus status,
                               Instant from, Instant to) { }
