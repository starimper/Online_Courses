package kz.kbtu.onlinecourses.catalog.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lesson")
public class LessonEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false, updatable = false)
    private CourseEntity course;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "content", nullable = false)
    private String content;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LessonEntity() {
    }

    public LessonEntity(UUID id,
                        CourseEntity course,
                        String title,
                        String content,
                        int position,
                        int durationMinutes,
                        Instant createdAt) {
        this.id = id;
        this.course = course;
        this.title = title;
        this.content = content;
        this.position = position;
        this.durationMinutes = durationMinutes;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public CourseEntity getCourse() { return course; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public int getPosition() { return position; }
    public int getDurationMinutes() { return durationMinutes; }
    public Instant getCreatedAt() { return createdAt; }
}
