package kz.kbtu.onlinecourses.enrollment.app;

public final class CatalogLookupException {
    private CatalogLookupException() { }
    public static class CourseNotFound extends RuntimeException { public CourseNotFound() { super("Published course not found"); } }
    public static class Conflict extends RuntimeException { public Conflict() { super("Catalog rejected the course lookup"); } }
    public static class Unavailable extends RuntimeException { public Unavailable() { super("Catalog service is unavailable"); } }
}
