package kz.kbtu.onlinecourses.catalog.infra.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.catalog.app.CatalogEventPublisherPort;
import kz.kbtu.onlinecourses.common.events.EventEnvelope;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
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
    public void publishSeatReserved(UUID enrollmentId, UUID courseId, UUID correlationId) {
        Map<String, Object> payload = Map.of(
                "enrollmentId", enrollmentId.toString(),
                "courseId", courseId.toString()
        );
        publish(EventTypes.SEAT_RESERVED, enrollmentId, correlationId, payload);
    }

    @Override
    public void publishSeatRejected(UUID enrollmentId, UUID courseId, String reason, UUID correlationId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("enrollmentId", enrollmentId.toString());
        payload.put("courseId", courseId.toString());
        payload.put("reason", reason);
        publish(EventTypes.SEAT_REJECTED, enrollmentId, correlationId, payload);
    }

    private void publish(EventTypes type, UUID enrollmentId, UUID correlationId, Map<String, Object> payload) {
        UUID effectiveCorrelationId = correlationId != null ? correlationId : UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = new EventEnvelope<>(
                UUID.randomUUID(),
                type.name(),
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
            throw new IllegalStateException("Failed to serialize catalog event " + type, e);
        }
    }
}
