package kz.kbtu.onlinecourses.catalog.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateLessonRequest(
        @Schema(example = "Introduction to Event Choreography")
        @NotBlank @Size(max = 200)
        String title,

        @Schema(example = "In this lesson we design order-independent Kafka consumers.")
        @NotBlank @Size(max = 10000)
        String content,

        @Schema(example = "1")
        @Min(1)
        int position,

        @Schema(example = "30")
        @Min(1)
        int durationMinutes
) {
}
