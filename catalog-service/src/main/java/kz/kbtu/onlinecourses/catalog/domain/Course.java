package kz.kbtu.onlinecourses.catalog.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Course aggregate enforcing catalog domain invariants without public setters.
 */
public class Course {
    private final UUID id;
    private final UUID teacherId;
    private String title;
    private String description;
    private Money price;
    private Capacity capacity;
    private final int reservedSeats;
    private CourseStatus status;
    private final Instant createdAt;
    private Instant updatedAt;

    public Course(UUID id,
                  UUID teacherId,
                  String title,
                  String description,
                  Money price,
                  Capacity capacity,
                  int reservedSeats,
                  CourseStatus status,
                  Instant createdAt,
                  Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "Course id must not be null");
        this.teacherId = Objects.requireNonNull(teacherId, "Teacher id must not be null");
        this.title = requireTitle(title);
        this.description = description;
        this.price = Objects.requireNonNull(price, "Price must not be null");
        this.capacity = Objects.requireNonNull(capacity, "Capacity must not be null");
        if (reservedSeats < 0 || reservedSeats > capacity.value()) {
            throw new CatalogConflictException("Reserved seats must be between 0 and capacity");
        }
        this.reservedSeats = reservedSeats;
        this.status = Objects.requireNonNull(status, "Status must not be null");
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.updatedAt = updatedAt != null ? updatedAt : this.createdAt;
    }

    public static Course createDraft(UUID teacherId, String title, String description, Money price, Capacity capacity) {
        Instant now = Instant.now();
        return new Course(
                UUID.randomUUID(),
                teacherId,
                title,
                description,
                price,
                capacity,
                0,
                CourseStatus.DRAFT,
                now,
                now
        );
    }

    public void assertOwnedBy(UUID actorTeacherId) {
        if (!this.teacherId.equals(actorTeacherId)) {
            throw new CatalogAccessDeniedException("Only the course owner may modify this course");
        }
    }

    public void updateDetails(String newTitle, String newDescription, Money newPrice, Capacity newCapacity) {
        Objects.requireNonNull(newPrice, "Price must not be null");
        Objects.requireNonNull(newCapacity, "Capacity must not be null");
        if (newCapacity.value() < this.reservedSeats) {
            throw new CatalogConflictException(
                    "Capacity (" + newCapacity.value() + ") cannot be less than reserved seats (" + this.reservedSeats + ")"
            );
        }
        this.title = requireTitle(newTitle);
        this.description = newDescription;
        this.price = newPrice;
        this.capacity = newCapacity;
        this.updatedAt = Instant.now();
    }

    public void publish(long lessonCount) {
        if (this.status == CourseStatus.PUBLISHED) {
            throw new CatalogConflictException("Course is already published");
        }
        if (lessonCount < 1) {
            throw new CatalogConflictException("Course must have at least one lesson before publishing");
        }
        if (this.price.amount().signum() < 0) {
            throw new CatalogConflictException("Course price must be non-negative");
        }
        if (this.capacity.value() <= 0) {
            throw new CatalogConflictException("Course capacity must be greater than zero");
        }
        this.status = CourseStatus.PUBLISHED;
        this.updatedAt = Instant.now();
    }

    public int freeSeats() {
        return Math.max(0, capacity.value() - reservedSeats);
    }

    private static String requireTitle(String value) {
        if (value == null || value.isBlank()) {
            throw new CatalogValidationException("Course title must not be blank");
        }
        return value.trim();
    }

    public UUID id() { return id; }
    public UUID teacherId() { return teacherId; }
    public String title() { return title; }
    public String description() { return description; }
    public Money price() { return price; }
    public Capacity capacity() { return capacity; }
    public int reservedSeats() { return reservedSeats; }
    public CourseStatus status() { return status; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
