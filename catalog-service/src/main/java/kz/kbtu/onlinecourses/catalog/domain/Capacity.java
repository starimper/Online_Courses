package kz.kbtu.onlinecourses.catalog.domain;

public record Capacity(int value) {
    public Capacity {
        if (value <= 0) {
            throw new CatalogValidationException("Course capacity must be greater than zero");
        }
    }
}
