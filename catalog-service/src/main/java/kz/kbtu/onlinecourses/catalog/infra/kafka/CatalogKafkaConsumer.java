package kz.kbtu.onlinecourses.catalog.infra.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.catalog.app.SeatReservationService;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CatalogKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(CatalogKafkaConsumer.class);

    private final SeatReservationService seatReservationService;
    private final ObjectMapper objectMapper;

    public CatalogKafkaConsumer(SeatReservationService seatReservationService, ObjectMapper objectMapper) {
        this.seatReservationService = seatReservationService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = {EventTopics.ENROLLMENT, EventTopics.PAYMENT},
            groupId = "${spring.kafka.consumer.group-id:catalog-service}"
    )
    public void onEvent(String rawMessage) {
        JsonNode root = parseJson(rawMessage);
        String typeName = requireText(root, "type");
        UUID enrollmentId = requireUuid(root, "enrollmentId");
        UUID correlationId = parseOptionalUuid(root.path("correlationId"));

        if (correlationId != null) {
            MDC.put("correlationId", correlationId.toString());
        }
        try {
            EventTypes eventType = parseEventType(typeName);
            switch (eventType) {
                case ENROLLMENT_REQUESTED -> {
                    UUID courseId = requireUuid(root.path("payload"), "courseId");
                    seatReservationService.reserveSeat(enrollmentId, courseId, correlationId);
                }
                case ENROLLMENT_CANCELLED, PAYMENT_FAILED, PAYMENT_REFUNDED ->
                        seatReservationService.releaseSeat(enrollmentId);
                default -> log.debug("Ignoring event type={} for enrollmentId={}", eventType, enrollmentId);
            }
        } finally {
            MDC.remove("correlationId");
        }
    }

    private JsonNode parseJson(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            throw new IllegalArgumentException("Kafka message payload must not be blank");
        }
        try {
            return objectMapper.readTree(rawMessage);
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed JSON in Kafka message", e);
        }
    }

    private EventTypes parseEventType(String typeName) {
        for (EventTypes candidate : EventTypes.values()) {
            if (candidate.wireName().equals(typeName) || candidate.name().equals(typeName)) {
                return candidate;
            }
        }
        throw new IllegalArgumentException("Unknown event type: " + typeName);
    }

    private String requireText(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException("Missing required field: " + field);
        }
        return value.asText();
    }

    private UUID requireUuid(JsonNode node, String field) {
        String text = requireText(node, field);
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid UUID for field " + field + ": " + text, e);
        }
    }

    private UUID parseOptionalUuid(JsonNode node) {
        if (node == null || !node.isTextual() || node.asText().isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(node.asText());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
