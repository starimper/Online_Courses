package kz.kbtu.onlinecourses.enrollment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Enrollment {
    private final UUID id;
    private final UUID studentId;
    private final UUID courseId;
    private final String courseTitle;
    private final UUID teacherId;
    private final Instant createdAt;
    private final BigDecimal price;
    private final String currency;
    private String paymentMethod;
    private EnrollmentStatus status;
    private CancellationReason cancellationReason;
    private long version;
    private final List<EnrollmentHistoryEntry> history;

    private Enrollment(UUID id, UUID studentId, UUID courseId, String courseTitle, UUID teacherId,
                       BigDecimal price, String currency, String paymentMethod, EnrollmentStatus status,
                       CancellationReason cancellationReason, Instant createdAt, long version, List<EnrollmentHistoryEntry> history) {
        this.id = id;
        this.studentId = studentId;
        this.courseId = courseId;
        this.courseTitle = courseTitle;
        this.teacherId = teacherId;
        this.createdAt = createdAt;
        this.price = price;
        this.currency = currency;
        this.paymentMethod = paymentMethod;
        this.status = status;
        this.cancellationReason = cancellationReason;
        this.version = version;
        this.history = new ArrayList<>(history);
    }

    public static Enrollment request(UUID studentId, UUID courseId, String courseTitle, UUID teacherId,
                                     BigDecimal price, String currency, String paymentMethod, Instant now) {
        Enrollment enrollment = new Enrollment(UUID.randomUUID(), studentId, courseId, courseTitle, teacherId,
                price, currency, paymentMethod, EnrollmentStatus.PENDING, null, now, 0, List.of());
        enrollment.record(now, "REQUESTED");
        return enrollment;
    }

    public static Enrollment restore(UUID id, UUID studentId, UUID courseId, String courseTitle, UUID teacherId,
                                     BigDecimal price, String currency, String paymentMethod, EnrollmentStatus status,
                                     CancellationReason cancellationReason, Instant createdAt, long version,
                                     List<EnrollmentHistoryEntry> history) {
        return new Enrollment(id, studentId, courseId, courseTitle, teacherId, price, currency, paymentMethod,
                status, cancellationReason, createdAt, version, history);
    }

    public boolean confirm(Instant now, String source) {
        if (status != EnrollmentStatus.PENDING) return false;
        status = EnrollmentStatus.CONFIRMED;
        record(now, source);
        return true;
    }

    public boolean choosePaymentMethod(String paymentMethod) {
        if (status != EnrollmentStatus.PENDING || paymentMethod == null || paymentMethod.isBlank()) return false;
        this.paymentMethod = paymentMethod;
        return true;
    }

    public boolean cancel(CancellationReason reason, Instant now, String source) {
        if (status != EnrollmentStatus.PENDING && status != EnrollmentStatus.CONFIRMED) return false;
        status = EnrollmentStatus.CANCELLED;
        cancellationReason = reason;
        record(now, source);
        return true;
    }

    public void complete(Instant now, String source) {
        if (status != EnrollmentStatus.CONFIRMED) throw new IllegalStateException("Only a confirmed enrollment can be completed");
        status = EnrollmentStatus.COMPLETED;
        record(now, source);
    }

    private void record(Instant now, String source) {
        history.add(new EnrollmentHistoryEntry(UUID.randomUUID(), status, cancellationReason, now, source));
    }

    public UUID id() { return id; }
    public UUID studentId() { return studentId; }
    public UUID courseId() { return courseId; }
    public String courseTitle() { return courseTitle; }
    public UUID teacherId() { return teacherId; }
    public Instant createdAt() { return createdAt; }
    public BigDecimal price() { return price; }
    public String currency() { return currency; }
    public String paymentMethod() { return paymentMethod; }
    public EnrollmentStatus status() { return status; }
    public CancellationReason cancellationReason() { return cancellationReason; }
    public long version() { return version; }
    public List<EnrollmentHistoryEntry> history() { return List.copyOf(history); }
}
