package kz.kbtu.onlinecourses.catalog.web.dto;

import kz.kbtu.onlinecourses.catalog.domain.CourseStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CourseSummaryResponse(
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
