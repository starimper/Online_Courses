package kz.kbtu.onlinecourses.catalog.domain;

import java.util.Optional;
import java.util.UUID;

public interface SeatReservationRepository {
    Optional<SeatReservation> findByEnrollmentId(UUID enrollmentId);

    boolean tryReserveSeatAtomically(UUID enrollmentId, UUID courseId);

    boolean tryReleaseSeatAtomically(UUID enrollmentId);
}
