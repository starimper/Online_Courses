package kz.kbtu.onlinecourses.enrollment.infra.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.common.events.EventEnvelope;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import kz.kbtu.onlinecourses.enrollment.app.EnrollmentApplicationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class EnrollmentEventConsumer {
    private static final Logger log = LoggerFactory.getLogger(EnrollmentEventConsumer.class);
    private static final TypeReference<EventEnvelope<JsonNode>> ENVELOPE_TYPE = new TypeReference<>() { };
    private final ObjectMapper mapper;
    private final EnrollmentApplicationService service;

    public EnrollmentEventConsumer(ObjectMapper mapper, EnrollmentApplicationService service) {
        this.mapper = mapper;
        this.service = service;
    }

    @KafkaListener(topics = {"${app.kafka.catalog-topic}", "${app.kafka.payment-topic}"},
            groupId = "${spring.kafka.consumer.group-id}")
    public void consume(String raw) {
        EventEnvelope<JsonNode> event;
        try {
            event = mapper.readValue(raw, ENVELOPE_TYPE);
            validate(event);
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw new MalformedEnrollmentEventException("Malformed or unsupported event envelope", exception);
        }
        MDC.put("correlationId", event.correlationId().toString());
        try {
            service.applyIncomingEvent(new EventEnvelope<>(event.eventId(), event.type(), event.version(),
                    event.occurredAt(), event.enrollmentId(), event.correlationId(), event.payload()));
        } finally {
            MDC.remove("correlationId");
        }
    }

    private void validate(EventEnvelope<JsonNode> event) {
        if (event == null || event.eventId() == null || event.type() == null || event.version() != 1
                || event.occurredAt() == null || event.enrollmentId() == null || event.correlationId() == null
                || event.payload() == null || !event.payload().isObject()) {
            throw new IllegalArgumentException("Required envelope fields are missing or version is unsupported");
        }
        if (!EventTypes.SEAT_RESERVED.wireName().equals(event.type()) && !EventTypes.SEAT_REJECTED.wireName().equals(event.type())
                && !EventTypes.PAYMENT_COMPLETED.wireName().equals(event.type()) && !EventTypes.PAYMENT_FAILED.wireName().equals(event.type())
                && !EventTypes.PAYMENT_REFUNDED.wireName().equals(event.type())) {
            throw new IllegalArgumentException("Unsupported event type: " + event.type());
        }
        JsonNode payload = event.payload();
        switch (event.type()) {
            case "SeatReserved" -> { requireUuid(payload, "courseId"); requireUuid(payload, "teacherId"); }
            case "SeatRejected" -> { requireUuid(payload, "courseId"); requireText(payload, "reason"); }
            case "PaymentCompleted" -> {
                requireUuid(payload, "paymentId");
                if (!payload.hasNonNull("amount") || !payload.get("amount").isNumber()) throw new IllegalArgumentException("amount is required");
                requireCurrency(payload);
            }
            case "PaymentFailed" -> { requireUuid(payload, "paymentId"); requireText(payload, "failureCode"); }
            case "PaymentRefunded" -> { requireUuid(payload, "paymentId"); requireText(payload, "reason"); }
            default -> throw new IllegalArgumentException("Unsupported event type: " + event.type());
        }
        log.debug("Received {} for enrollment {}", event.type(), event.enrollmentId());
    }

    private void requireUuid(JsonNode payload, String field) {
        requireText(payload, field);
        try { java.util.UUID.fromString(payload.get(field).asText()); }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException(field + " must be a UUID", invalid); }
    }

    private void requireText(JsonNode payload, String field) {
        if (!payload.hasNonNull(field) || !payload.get(field).isTextual() || payload.get(field).asText().isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }

    private void requireCurrency(JsonNode payload) {
        requireText(payload, "currency");
        if (!payload.get("currency").asText().matches("[A-Z]{3}")) throw new IllegalArgumentException("currency must be a 3-letter code");
    }
}
