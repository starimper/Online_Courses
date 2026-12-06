package kz.kbtu.onlinecourses.common.events;

public final class EventTopics {
    public static final String ENROLLMENT = "enrollment.events";
    public static final String CATALOG = "catalog.events";
    public static final String PAYMENT = "payment.events";
    public static final String DEAD_LETTER_SUFFIX = ".DLT";

    private EventTopics() { }
}
