package kz.kbtu.onlinecourses.payment.infra.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.common.events.*;
import kz.kbtu.onlinecourses.payment.app.PaymentEventPublisher;
import kz.kbtu.onlinecourses.payment.domain.Payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.UUID;

@Component
public class PaymentKafkaPublisher implements PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentKafkaPublisher.class);
    private static final int VERSION = 1;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public PaymentKafkaPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void paymentCompleted(Payment p, UUID correlationId) {
        publish(EventTypes.PAYMENT_COMPLETED, p, correlationId,
                new PaymentCompletedPayload(p.id(), p.money().amount(), p.money().currency()));
    }

    @Override
    public void paymentFailed(Payment p, UUID correlationId) {
        publish(EventTypes.PAYMENT_FAILED, p, correlationId,
                new PaymentFailedPayload(p.id(), p.lastErrorCode()));
    }

    @Override
    public void paymentRefunded(Payment p, UUID correlationId) {
        publish(EventTypes.PAYMENT_REFUNDED, p, correlationId,
                new PaymentRefundedPayload(p.id(), p.refundReason()));
    }

    private <T> void publish(EventTypes type, Payment p, UUID correlationId, T payload) {
        EventEnvelope<T> envelope = new EventEnvelope<>(UUID.randomUUID(), type.wireName(), VERSION,
                Instant.now(), p.enrollmentId(),
                correlationId != null ? correlationId : UUID.randomUUID(), payload);
        String json;
        try {
            json = objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize " + type.wireName(), e);
        }
        sendAfterCommit(p.enrollmentId().toString(), json, type);
    }

    private void sendAfterCommit(String key, String json, EventTypes type) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(key, json, type);
                }
            });
        } else {
            send(key, json, type);
        }
    }

    private void send(String key, String json, EventTypes type) {
        kafkaTemplate.send(EventTopics.PAYMENT, key, json).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish {} for enrollment {}", type.wireName(), key, ex);
            } else {
                log.info("Published {} for enrollment {}", type.wireName(), key);
            }
        });
    }
}