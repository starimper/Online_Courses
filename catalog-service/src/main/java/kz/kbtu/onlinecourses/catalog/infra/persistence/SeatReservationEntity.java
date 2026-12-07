package kz.kbtu.onlinecourses.catalog.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import kz.kbtu.onlinecourses.catalog.domain.ReservationStatus;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seat_reservation")
public class SeatReservationEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "enrollment_id", nullable = false, unique = true, updatable = false)
    private UUID enrollmentId;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SeatReservationEntity() {
    }

    public SeatReservationEntity(UUID id,
                                 UUID enrollmentId,
                                 UUID courseId,
                                 ReservationStatus status,
                                 Instant createdAt,
                                 Instant updatedAt) {
        this.id = id;
        this.enrollmentId = enrollmentId;
        this.courseId = courseId;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getEnrollmentId() { return enrollmentId; }
    public UUID getCourseId() { return courseId; }
    public ReservationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
