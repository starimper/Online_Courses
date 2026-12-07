package kz.kbtu.onlinecourses.catalog.web;

import kz.kbtu.onlinecourses.catalog.domain.CatalogAccessDeniedException;
import kz.kbtu.onlinecourses.catalog.domain.CatalogConflictException;
import kz.kbtu.onlinecourses.catalog.domain.CatalogNotFoundException;
import kz.kbtu.onlinecourses.catalog.domain.CatalogValidationException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CatalogExceptionHandler {

    @ExceptionHandler(CatalogNotFoundException.class)
    ProblemDetail handleNotFound(CatalogNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Not found", ex.getMessage(), "CATALOG_NOT_FOUND");
    }

    @ExceptionHandler(CatalogConflictException.class)
    ProblemDetail handleConflict(CatalogConflictException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "CATALOG_CONFLICT");
    }

    @ExceptionHandler(CatalogAccessDeniedException.class)
    ProblemDetail handleForbidden(CatalogAccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage(), "CATALOG_FORBIDDEN");
    }

    @ExceptionHandler(CatalogValidationException.class)
    ProblemDetail handleValidation(CatalogValidationException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", ex.getMessage(), "CATALOG_INVALID_REQUEST");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail, String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("about:blank"));
        problem.setProperty("code", code);
        return problem;
    }
}
