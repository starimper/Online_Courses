package kz.kbtu.onlinecourses.enrollment.domain;

import java.time.Instant;
import java.util.UUID;

public record EnrollmentHistoryEntry(UUID id, EnrollmentStatus status, CancellationReason reason,
                                     Instant occurredAt, String source) { }
