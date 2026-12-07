package kz.kbtu.onlinecourses.catalog.infra.persistence;

import kz.kbtu.onlinecourses.catalog.domain.CourseStatus;
import kz.kbtu.onlinecourses.catalog.domain.CourseSummary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface CourseJpaRepository extends JpaRepository<CourseEntity, UUID> {

    Optional<CourseEntity> findByIdAndStatus(UUID id, CourseStatus status);

    @Query(
            value = """
                    SELECT new kz.kbtu.onlinecourses.catalog.domain.CourseSummary(
                        c.id,
                        c.teacherId,
                        c.title,
                        c.description,
                        c.price,
                        c.currency,
                        c.capacity,
                        c.reservedSeats,
                        (c.capacity - c.reservedSeats),
                        c.status,
                        COUNT(l.id),
                        c.createdAt
                    )
                    FROM CourseEntity c
                    LEFT JOIN c.lessons l
                    WHERE c.status = kz.kbtu.onlinecourses.catalog.domain.CourseStatus.PUBLISHED
                      AND (:query = '' OR LOWER(c.title) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:teacherId IS NULL OR c.teacherId = :teacherId)
                      AND (:maxPrice IS NULL OR c.price <= :maxPrice)
                    GROUP BY c.id, c.teacherId, c.title, c.description, c.price, c.currency,
                             c.capacity, c.reservedSeats, c.status, c.createdAt
                    """,
            countQuery = """
                    SELECT COUNT(c.id)
                    FROM CourseEntity c
                    WHERE c.status = kz.kbtu.onlinecourses.catalog.domain.CourseStatus.PUBLISHED
                      AND (:query = '' OR LOWER(c.title) LIKE LOWER(CONCAT('%', :query, '%')))
                      AND (:teacherId IS NULL OR c.teacherId = :teacherId)
                      AND (:maxPrice IS NULL OR c.price <= :maxPrice)
                    """
    )
    Page<CourseSummary> searchPublished(@Param("query") String query,
                                        @Param("teacherId") UUID teacherId,
                                        @Param("maxPrice") BigDecimal maxPrice,
                                        Pageable pageable);

    @Query(
            value = """
                    SELECT new kz.kbtu.onlinecourses.catalog.domain.CourseSummary(
                        c.id,
                        c.teacherId,
                        c.title,
                        c.description,
                        c.price,
                        c.currency,
                        c.capacity,
                        c.reservedSeats,
                        (c.capacity - c.reservedSeats),
                        c.status,
                        COUNT(l.id),
                        c.createdAt
                    )
                    FROM CourseEntity c
                    LEFT JOIN c.lessons l
                    WHERE c.teacherId = :teacherId
                    GROUP BY c.id, c.teacherId, c.title, c.description, c.price, c.currency,
                             c.capacity, c.reservedSeats, c.status, c.createdAt
                    """,
            countQuery = "SELECT COUNT(c.id) FROM CourseEntity c WHERE c.teacherId = :teacherId"
    )
    Page<CourseSummary> findTeacherCourses(@Param("teacherId") UUID teacherId, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = """
                    UPDATE course
                    SET reserved_seats = reserved_seats + 1, updated_at = NOW()
                    WHERE id = :courseId
                      AND status = 'PUBLISHED'
                      AND reserved_seats < capacity
                    """,
            nativeQuery = true
    )
    int incrementReservedSeats(@Param("courseId") UUID courseId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = """
                    UPDATE course
                    SET reserved_seats = reserved_seats - 1, updated_at = NOW()
                    WHERE id = :courseId
                      AND reserved_seats > 0
                    """,
            nativeQuery = true
    )
    int decrementReservedSeats(@Param("courseId") UUID courseId);
}
