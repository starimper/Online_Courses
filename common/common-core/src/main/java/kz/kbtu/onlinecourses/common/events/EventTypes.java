package kz.kbtu.onlinecourses.common.events;

public enum EventTypes {
    ENROLLMENT_REQUESTED("EnrollmentRequested"),
    ENROLLMENT_CANCELLED("EnrollmentCancelled"),
    SEAT_RESERVED("SeatReserved"),
    SEAT_REJECTED("SeatRejected"),
    PAYMENT_COMPLETED("PaymentCompleted"),
    PAYMENT_FAILED("PaymentFailed"),
    PAYMENT_REFUNDED("PaymentRefunded");

    private final String wireName;

    EventTypes(String wireName) { this.wireName = wireName; }

    public String wireName() { return wireName; }
}
