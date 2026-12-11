package kz.kbtu.onlinecourses.catalog.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateCourseRequest(
        @Schema(example = "Distributed Systems with Spring")
        @NotBlank @Size(max = 200)
        String title,

        @Schema(example = "Deep dive into microservices, Kafka, and PostgreSQL.")
        @Size(max = 4000)
        String description,

        @Schema(example = "59.99")
        @NotNull @DecimalMin("0.00")
        BigDecimal price,

        @Schema(example = "KZT")
        @Pattern(regexp = "^[A-Za-z]{3}$", message = "Currency must be a 3-letter ISO code")
        String currency,

        @Schema(example = "25")
        @Min(1)
        int capacity
) {
}
