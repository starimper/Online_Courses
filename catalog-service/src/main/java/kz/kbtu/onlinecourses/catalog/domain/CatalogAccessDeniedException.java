package kz.kbtu.onlinecourses.catalog.domain;

public class CatalogAccessDeniedException extends RuntimeException {
    public CatalogAccessDeniedException(String message) {
        super(message);
    }
}
