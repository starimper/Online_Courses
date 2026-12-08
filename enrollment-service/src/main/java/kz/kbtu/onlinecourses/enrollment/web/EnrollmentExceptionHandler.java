package kz.kbtu.onlinecourses.enrollment.web;

import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentErrors;
import kz.kbtu.onlinecourses.enrollment.app.CatalogLookupException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.validation.ConstraintViolationException;
import java.net.URI;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class EnrollmentExceptionHandler {
    @ExceptionHandler({EnrollmentErrors.NotFound.class, CatalogLookupException.CourseNotFound.class})
    ProblemDetail notFound(RuntimeException exception) { return problem(HttpStatus.NOT_FOUND, "Resource not found", exception.getMessage()); }

    @ExceptionHandler({EnrollmentErrors.Forbidden.class, org.springframework.security.access.AccessDeniedException.class})
    ProblemDetail forbidden(RuntimeException exception) { return problem(HttpStatus.FORBIDDEN, "Forbidden", exception.getMessage()); }

    @ExceptionHandler({EnrollmentErrors.Conflict.class, DataIntegrityViolationException.class,
            ObjectOptimisticLockingFailureException.class, CatalogLookupException.Conflict.class})
    ProblemDetail conflict(RuntimeException exception) {
        String detail;
        if (exception instanceof DataIntegrityViolationException) {
            detail = hasConstraint(exception, "uq_enrollment_active_student_course")
                    ? "An active enrollment already exists for this student and course"
                    : "The request conflicts with an enrollment data constraint";
        } else if (exception instanceof ObjectOptimisticLockingFailureException) {
            detail = "The enrollment changed concurrently; reload it and retry";
        } else {
            detail = exception.getMessage();
        }
        return problem(HttpStatus.CONFLICT, "Conflict", detail);
    }

    private boolean hasConstraint(Throwable exception, String constraintName) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().contains(constraintName)) return true;
        }
        return false;
    }

    @ExceptionHandler({CatalogLookupException.Unavailable.class})
    ProblemDetail unavailable(RuntimeException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Catalog unavailable", exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception.getMessage());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail constraintViolation(ConstraintViolationException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", "Request parameters failed validation");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setTitle(title);
        p.setType(URI.create("about:blank"));
        p.setProperty("errorCode", title.toUpperCase().replace(' ', '_'));
        return p;
    }
}
