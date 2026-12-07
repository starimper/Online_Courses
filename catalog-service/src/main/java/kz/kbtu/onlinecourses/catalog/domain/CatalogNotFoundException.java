package kz.kbtu.onlinecourses.catalog.domain;

public class CatalogNotFoundException extends RuntimeException {
    public CatalogNotFoundException(String message) {
        super(message);
    }
}
