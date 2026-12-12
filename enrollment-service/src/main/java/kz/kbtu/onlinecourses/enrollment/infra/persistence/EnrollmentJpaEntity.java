package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import kz.kbtu.onlinecourses.enrollment.domain.CancellationReason;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "enrollment")
public class EnrollmentJpaEntity {
    @Id private UUID id;
    @Column(name = "student_id", nullable = false) private UUID studentId;
    @Column(name = "course_id", nullable = false) private UUID courseId;
    @Column(name = "course_title", nullable = false, length = 200) private String courseTitle;
    @Column(name = "teacher_id", nullable = false) private UUID teacherId;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal price;
    @Column(nullable = false, length = 3) private String currency;
    @Column(name = "payment_method", nullable = false, length = 40) private String paymentMethod;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private EnrollmentStatus status;
    @Enumerated(EnumType.STRING) @Column(name = "cancel_reason", length = 32) private CancellationReason cancellationReason;
    @Column(name = "created_at", nullable = false, updatable = false) private java.time.Instant createdAt;
    @Version @Column(nullable = false) private Long version;
    @OneToMany(mappedBy = "enrollment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("occurredAt ASC, id ASC") private List<EnrollmentHistoryJpaEntity> history = new ArrayList<>();

    protected EnrollmentJpaEntity() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getStudentId() { return studentId; }
    public void setStudentId(UUID studentId) { this.studentId = studentId; }
    public UUID getCourseId() { return courseId; }
    public void setCourseId(UUID courseId) { this.courseId = courseId; }
    public String getCourseTitle() { return courseTitle; }
    public void setCourseTitle(String courseTitle) { this.courseTitle = courseTitle; }
    public UUID getTeacherId() { return teacherId; }
    public void setTeacherId(UUID teacherId) { this.teacherId = teacherId; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public EnrollmentStatus getStatus() { return status; }
    public void setStatus(EnrollmentStatus status) { this.status = status; }
    public CancellationReason getCancellationReason() { return cancellationReason; }
    public void setCancellationReason(CancellationReason cancellationReason) { this.cancellationReason = cancellationReason; }
    public java.time.Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(java.time.Instant createdAt) { this.createdAt = createdAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public List<EnrollmentHistoryJpaEntity> getHistory() { return history; }
}
