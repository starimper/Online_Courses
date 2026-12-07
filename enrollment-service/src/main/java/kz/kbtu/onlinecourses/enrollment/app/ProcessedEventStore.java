package kz.kbtu.onlinecourses.enrollment.app;

import java.util.UUID;

public interface ProcessedEventStore {
    boolean contains(UUID eventId);
    void record(UUID eventId, String eventType);
}
