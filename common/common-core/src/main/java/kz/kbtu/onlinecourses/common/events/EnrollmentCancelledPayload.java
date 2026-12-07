package kz.kbtu.onlinecourses.common.events;

import java.util.UUID;

public record EnrollmentCancelledPayload(UUID studentId, UUID courseId, String reason) { }
