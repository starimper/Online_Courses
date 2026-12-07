package kz.kbtu.onlinecourses.catalog.web.dto;

import java.time.Instant;
import java.util.UUID;

public record LessonResponse(
        UUID id,
        UUID courseId,
        String title,
        String content,
        int position,
        int durationMinutes,
        Instant createdAt
) {
}
