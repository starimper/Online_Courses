package kz.kbtu.onlinecourses.catalog.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CourseSummary(
        UUID id,
        UUID teacherId,
        String title,
        String description,
        BigDecimal price,
        String currency,
        int capacity,
        int reservedSeats,
        int freeSeats,
        CourseStatus status,
        long lessonCount,
        Instant createdAt
) {
}
