package kz.kbtu.onlinecourses.enrollment.infra.kafka;

public class MalformedEnrollmentEventException extends RuntimeException {
    public MalformedEnrollmentEventException(String message) { super(message); }
    public MalformedEnrollmentEventException(String message, Throwable cause) { super(message, cause); }
}
