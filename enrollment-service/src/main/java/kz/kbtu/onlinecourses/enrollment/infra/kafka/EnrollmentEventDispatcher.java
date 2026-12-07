package kz.kbtu.onlinecourses.enrollment.infra.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import kz.kbtu.onlinecourses.enrollment.app.OutboundEnrollmentEvent;
import kz.kbtu.onlinecourses.enrollment.infra.persistence.EnrollmentOutboxJpaEntity;
import kz.kbtu.onlinecourses.enrollment.infra.persistence.EnrollmentOutboxRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Component
public class EnrollmentEventDispatcher {
    private final ObjectMapper objectMapper;
    private final EnrollmentOutboxRepository outbox;

    public EnrollmentEventDispatcher(ObjectMapper objectMapper, EnrollmentOutboxRepository outbox) {
        this.objectMapper = objectMapper;
        this.outbox = outbox;
    }

    @EventListener
    @Transactional
    public void enqueue(OutboundEnrollmentEvent localEvent) {
        try {
            String json = objectMapper.writeValueAsString(localEvent.envelope());
            UUID id = localEvent.envelope().eventId();
            outbox.save(new EnrollmentOutboxJpaEntity(id, EventTopics.ENROLLMENT,
                    localEvent.envelope().enrollmentId().toString(), json, Instant.now()));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize enrollment event " + localEvent.envelope().eventId(), exception);
        }
    }
}
