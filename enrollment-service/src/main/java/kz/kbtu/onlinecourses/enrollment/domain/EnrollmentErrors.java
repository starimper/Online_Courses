package kz.kbtu.onlinecourses.enrollment.domain;

public final class EnrollmentErrors {
    private EnrollmentErrors() { }

    public static class NotFound extends RuntimeException { public NotFound() { super("Enrollment not found"); } }
    public static class Conflict extends RuntimeException { public Conflict(String message) { super(message); } }
    public static class Forbidden extends RuntimeException { public Forbidden() { super("You are not allowed to access this enrollment"); } }
}
