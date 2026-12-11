package kz.kbtu.onlinecourses.enrollment.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public final class EnrollmentRequests {
    private EnrollmentRequests() { }
    public record Create(@NotNull UUID courseId,
                         @NotBlank @Pattern(regexp = "pm_(pending|test_(ok|declined|flaky))") String paymentMethod) { }
    public record Pay(@NotBlank @Pattern(regexp = "pm_test_(ok|declined|flaky)") String paymentMethod) { }
}
