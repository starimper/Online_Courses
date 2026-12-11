package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lesson_progress")
public class LessonProgressJpaEntity {
    @Id private UUID id;
    @Column(name = "enrollment_id", nullable = false) private UUID enrollmentId;
    @Column(name = "lesson_id", nullable = false) private UUID lessonId;
    @Column(name = "completed_at", nullable = false) private Instant completedAt;

    protected LessonProgressJpaEntity() { }

    public LessonProgressJpaEntity(UUID id, UUID enrollmentId, UUID lessonId, Instant completedAt) {
        this.id = id;
        this.enrollmentId = enrollmentId;
        this.lessonId = lessonId;
        this.completedAt = completedAt;
    }

    public UUID getId() { return id; }
    public UUID getEnrollmentId() { return enrollmentId; }
    public UUID getLessonId() { return lessonId; }
    public Instant getCompletedAt() { return completedAt; }
}
