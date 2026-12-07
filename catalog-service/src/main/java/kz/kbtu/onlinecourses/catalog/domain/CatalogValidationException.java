package kz.kbtu.onlinecourses.catalog.domain;

public class CatalogValidationException extends RuntimeException {
    public CatalogValidationException(String message) {
        super(message);
    }
}
