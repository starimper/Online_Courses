package kz.kbtu.onlinecourses.catalog.infra.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.catalog.app.CatalogEventPublisherPort;
import kz.kbtu.onlinecourses.common.events.EventEnvelope;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import kz.kbtu.onlinecourses.common.events.SeatRejectedPayload;
import kz.kbtu.onlinecourses.common.events.SeatReservedPayload;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class CatalogKafkaPublisher implements CatalogEventPublisherPort {

    private static final int EVENT_VERSION = 1;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public CatalogKafkaPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishSeatReserved(UUID enrollmentId, UUID courseId, UUID teacherId, UUID correlationId) {
        SeatReservedPayload payload = new SeatReservedPayload(courseId, teacherId);
        publish(EventTypes.SEAT_RESERVED, enrollmentId, correlationId, payload);
    }

    @Override
    public void publishSeatRejected(UUID enrollmentId, UUID courseId, String reason, UUID correlationId) {
        SeatRejectedPayload payload = new SeatRejectedPayload(courseId, reason);
        publish(EventTypes.SEAT_REJECTED, enrollmentId, correlationId, payload);
    }

    private <T> void publish(EventTypes type, UUID enrollmentId, UUID correlationId, T payload) {
        UUID effectiveCorrelationId = correlationId != null ? correlationId : UUID.randomUUID();
        EventEnvelope<T> envelope = new EventEnvelope<>(
                UUID.randomUUID(),
                type.wireName(),
                EVENT_VERSION,
                Instant.now(),
                enrollmentId,
                effectiveCorrelationId,
                payload
        );
        try {
            String json = objectMapper.writeValueAsString(envelope);
            kafkaTemplate.send(EventTopics.CATALOG, enrollmentId.toString(), json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize catalog event " + type.wireName(), e);
        }
    }
}
