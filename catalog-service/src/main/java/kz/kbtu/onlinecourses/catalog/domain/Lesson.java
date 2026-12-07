package kz.kbtu.onlinecourses.catalog.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Lesson {
    private final UUID id;
    private final UUID courseId;
    private final String title;
    private final String content;
    private final int position;
    private final int durationMinutes;
    private final Instant createdAt;

    public Lesson(UUID id,
                  UUID courseId,
                  String title,
                  String content,
                  int position,
                  int durationMinutes,
                  Instant createdAt) {
        this.id = Objects.requireNonNull(id, "Lesson id must not be null");
        this.courseId = Objects.requireNonNull(courseId, "Course id must not be null");
        if (title == null || title.isBlank()) {
            throw new CatalogValidationException("Lesson title must not be blank");
        }
        if (content == null || content.isBlank()) {
            throw new CatalogValidationException("Lesson content must not be blank");
        }
        if (position <= 0) {
            throw new CatalogValidationException("Lesson position must be positive");
        }
        if (durationMinutes <= 0) {
            throw new CatalogValidationException("Lesson duration must be positive");
        }
        this.title = title.trim();
        this.content = content.trim();
        this.position = position;
        this.durationMinutes = durationMinutes;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public static Lesson create(UUID courseId, String title, String content, int position, int durationMinutes) {
        return new Lesson(UUID.randomUUID(), courseId, title, content, position, durationMinutes, Instant.now());
    }

    public UUID id() { return id; }
    public UUID courseId() { return courseId; }
    public String title() { return title; }
    public String content() { return content; }
    public int position() { return position; }
    public int durationMinutes() { return durationMinutes; }
    public Instant createdAt() { return createdAt; }
}
