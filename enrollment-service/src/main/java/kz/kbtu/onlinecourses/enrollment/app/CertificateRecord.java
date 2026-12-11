package kz.kbtu.onlinecourses.enrollment.app;

import java.time.Instant;
import java.util.UUID;

public record CertificateRecord(UUID id, UUID enrollmentId, UUID studentId, UUID courseId,
                                String courseTitle, Instant issuedAt) { }
