package kz.kbtu.onlinecourses.enrollment.infra.kafka;

import kz.kbtu.onlinecourses.enrollment.infra.persistence.EnrollmentOutboxJpaEntity;
import kz.kbtu.onlinecourses.enrollment.infra.persistence.EnrollmentOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class EnrollmentOutboxRelay {
    private static final Logger log = LoggerFactory.getLogger(EnrollmentOutboxRelay.class);
    private static final int BATCH_SIZE = 50;

    private final EnrollmentOutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;

    public EnrollmentOutboxRelay(EnrollmentOutboxRepository outbox, KafkaTemplate<String, String> kafka) {
        this.outbox = outbox;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${app.enrollment.outbox-poll-interval-ms:1000}")
    @Transactional
    public void publishPending() {
        List<EnrollmentOutboxJpaEntity> batch = outbox.lockUnpublished(BATCH_SIZE);
        for (EnrollmentOutboxJpaEntity message : batch) {
            try {
                kafka.send(message.getTopic(), message.getMessageKey(), message.getPayload()).get(3, TimeUnit.SECONDS);
                message.setPublishedAt(Instant.now());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while publishing enrollment outbox", interrupted);
            } catch (Exception failure) {
                log.warn("Outbox delivery failed; message {} will be retried", message.getId(), failure);
                throw new IllegalStateException("Outbox delivery failed for " + message.getId(), failure);
            }
        }
    }
}
