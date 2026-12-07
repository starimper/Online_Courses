package kz.kbtu.onlinecourses.catalog.infra.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SeatReservationJpaRepository extends JpaRepository<SeatReservationEntity, UUID> {

    Optional<SeatReservationEntity> findByEnrollmentId(UUID enrollmentId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = """
                    UPDATE seat_reservation
                    SET status = 'RELEASED', updated_at = NOW()
                    WHERE enrollment_id = :enrollmentId
                      AND status = 'RESERVED'
                    """,
            nativeQuery = true
    )
    int markReleasedIfReserved(@Param("enrollmentId") UUID enrollmentId);
}
