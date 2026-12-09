package kz.kbtu.onlinecourses.payment.infra.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.common.events.EnrollmentCancelledPayload;
import kz.kbtu.onlinecourses.common.events.EnrollmentRequestedPayload;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import kz.kbtu.onlinecourses.payment.app.PaymentProcessingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class PaymentKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentKafkaConsumer.class);
    private static final int SUPPORTED_VERSION = 1;
    private static final String CORRELATION_KEY = "correlationId";

    private final ObjectMapper objectMapper;
    private final PaymentProcessingService service;

    public PaymentKafkaConsumer(ObjectMapper objectMapper, PaymentProcessingService service) {
        this.objectMapper = objectMapper;
        this.service = service;
    }

    @KafkaListener(topics = EventTopics.ENROLLMENT)
    public void onEnrollmentEvent(String json) throws JsonProcessingException {
        handle(json);
    }

    @KafkaListener(topics = EventTopics.CATALOG)
    public void onCatalogEvent(String json) throws JsonProcessingException {
        handle(json);
    }

    private void handle(String json) throws JsonProcessingException {
        JsonNode root = objectMapper.readTree(json);
        EventTypes type = typeOf(requireText(root, "type"));
        if (root.path("version").asInt() != SUPPORTED_VERSION) {
            throw new IllegalArgumentException("Unsupported event version: " + root.path("version"));
        }
        UUID enrollmentId = UUID.fromString(requireText(root, "enrollmentId"));
        UUID correlationId = root.hasNonNull(CORRELATION_KEY)
                ? UUID.fromString(root.get(CORRELATION_KEY).asText())
                : UUID.randomUUID();
        JsonNode payload = root.path("payload");

        MDC.put(CORRELATION_KEY, correlationId.toString()); 
        try {
            log.info("Received {} for enrollment {}", type.wireName(), enrollmentId);
            switch (type) {
                case ENROLLMENT_REQUESTED -> service.onEnrollmentRequested(enrollmentId,
                        objectMapper.treeToValue(payload, EnrollmentRequestedPayload.class), correlationId);
                case ENROLLMENT_CANCELLED -> service.onEnrollmentCancelled(enrollmentId,
                        objectMapper.treeToValue(payload, EnrollmentCancelledPayload.class).reason(), correlationId);
                case SEAT_RESERVED -> service.onSeatReserved(enrollmentId, correlationId);
                case SEAT_REJECTED -> service.onSeatRejected(enrollmentId);
                default -> log.debug("Ignoring {} for enrollment {}", type.wireName(), enrollmentId);
            }
        } finally {
            MDC.remove(CORRELATION_KEY);
        }
    }

    private EventTypes typeOf(String wire) {
        for (EventTypes t : EventTypes.values()) {
            if (t.wireName().equals(wire)) {
                return t;
            }
        }
        throw new IllegalArgumentException("Unknown event type: " + wire);
    }

    private String requireText(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || node.asText().isBlank()) {
            throw new IllegalArgumentException("Missing field: " + field);
        }
        return node.asText();
    }
}