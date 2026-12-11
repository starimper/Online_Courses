package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "certificate")
public class CertificateJpaEntity {
    @Id private UUID id;
    @Column(name = "enrollment_id", nullable = false, unique = true) private UUID enrollmentId;
    @Column(name = "student_id", nullable = false) private UUID studentId;
    @Column(name = "course_id", nullable = false) private UUID courseId;
    @Column(name = "course_title", nullable = false, length = 200) private String courseTitle;
    @Column(name = "issued_at", nullable = false) private Instant issuedAt;

    protected CertificateJpaEntity() { }

    public CertificateJpaEntity(UUID id, UUID enrollmentId, UUID studentId, UUID courseId, String courseTitle, Instant issuedAt) {
        this.id = id;
        this.enrollmentId = enrollmentId;
        this.studentId = studentId;
        this.courseId = courseId;
        this.courseTitle = courseTitle;
        this.issuedAt = issuedAt;
    }

    public UUID getId() { return id; }
    public UUID getEnrollmentId() { return enrollmentId; }
    public UUID getStudentId() { return studentId; }
    public UUID getCourseId() { return courseId; }
    public String getCourseTitle() { return courseTitle; }
    public Instant getIssuedAt() { return issuedAt; }
}
