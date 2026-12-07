package kz.kbtu.onlinecourses.enrollment.web;

import kz.kbtu.onlinecourses.enrollment.domain.CancellationReason;
import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentHistoryEntry;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class EnrollmentResponses {
    private EnrollmentResponses() { }
    public record EnrollmentView(UUID id, UUID studentId, UUID courseId, String courseTitle, UUID teacherId,
                                 BigDecimal price, String currency, EnrollmentStatus status,
                                 CancellationReason cancelReason, long version) {
        public static EnrollmentView from(Enrollment e) {
            return new EnrollmentView(e.id(), e.studentId(), e.courseId(), e.courseTitle(), e.teacherId(), e.price(),
                    e.currency(), e.status(), e.cancellationReason(), e.version());
        }
    }
    public record HistoryEntry(UUID id, EnrollmentStatus status, CancellationReason cancelReason,
                               Instant occurredAt, String source) {
        public static HistoryEntry from(EnrollmentHistoryEntry e) {
            return new HistoryEntry(e.id(), e.status(), e.reason(), e.occurredAt(), e.source());
        }
    }
    public record PageView<T>(List<T> content, int page, int size, long totalElements, int totalPages) { }
}
