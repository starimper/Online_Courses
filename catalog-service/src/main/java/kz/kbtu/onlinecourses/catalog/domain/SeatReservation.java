package kz.kbtu.onlinecourses.catalog.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record SeatReservation(
        UUID id,
        UUID enrollmentId,
        UUID courseId,
        ReservationStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public SeatReservation {
        Objects.requireNonNull(id, "Reservation id must not be null");
        Objects.requireNonNull(enrollmentId, "Enrollment id must not be null");
        Objects.requireNonNull(courseId, "Course id must not be null");
        Objects.requireNonNull(status, "Reservation status must not be null");
    }
}
