package kz.kbtu.onlinecourses.catalog.app;

import java.util.UUID;

public interface CatalogEventPublisherPort {
    void publishSeatReserved(UUID enrollmentId, UUID courseId, UUID teacherId, UUID correlationId);

    void publishSeatRejected(UUID enrollmentId, UUID courseId, String reason, UUID correlationId);
}
