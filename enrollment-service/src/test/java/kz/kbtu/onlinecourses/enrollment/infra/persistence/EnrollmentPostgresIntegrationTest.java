package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.common.events.EventEnvelope;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import kz.kbtu.onlinecourses.common.events.PaymentCompletedPayload;
import kz.kbtu.onlinecourses.enrollment.app.EnrollmentStore;
import kz.kbtu.onlinecourses.enrollment.domain.Enrollment;
import kz.kbtu.onlinecourses.enrollment.domain.EnrollmentStatus;
import kz.kbtu.onlinecourses.enrollment.infra.kafka.EnrollmentOutboxRelay;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
class EnrollmentPostgresIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("enrollment_db").withUsername("enrollment_app").withPassword("integration-only");
    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    @Autowired EnrollmentStore store;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired ObjectMapper objectMapper;
    @Autowired EnrollmentOutboxRepository outbox;
    @Autowired EnrollmentOutboxRelay outboxRelay;

    @Test
    void flywaySchemaPersistsEnrollmentAndStatusHistory() {
        UUID studentId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        Enrollment created = Enrollment.request(studentId, courseId, "Distributed Systems", UUID.randomUUID(),
                new BigDecimal("25000.00"), "KZT", "pm_test_ok", Instant.now());

        store.save(created);
        Enrollment loaded = store.findById(created.id()).orElseThrow();

        assertEquals(studentId, loaded.studentId());
        assertEquals(courseId, loaded.courseId());
        assertEquals(EnrollmentStatus.PENDING, loaded.status());
        assertEquals(1, loaded.history().size());
        assertEquals("REQUESTED", loaded.history().getFirst().source());
    }

    @Test
    void onlyOneActiveEnrollmentPerStudentAndCourseIsAccepted() {
        UUID studentId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        store.save(Enrollment.request(studentId, courseId, "Distributed Systems", UUID.randomUUID(),
                new BigDecimal("25000.00"), "KZT", "pm_test_ok", Instant.now()));

        assertThrows(DataIntegrityViolationException.class, () -> store.save(Enrollment.request(studentId, courseId,
                "Distributed Systems", UUID.randomUUID(), new BigDecimal("25000.00"), "KZT", "pm_test_ok", Instant.now())));
    }

    @Test
    void paymentCompletedEventConfirmsEnrollmentThroughKafka() throws Exception {
        Enrollment created = store.save(Enrollment.request(UUID.randomUUID(), UUID.randomUUID(), "Distributed Systems",
                UUID.randomUUID(), new BigDecimal("25000.00"), "KZT", "pm_test_ok", Instant.now()));
        EventEnvelope<PaymentCompletedPayload> event = new EventEnvelope<>(UUID.randomUUID(),
                EventTypes.PAYMENT_COMPLETED.wireName(), 1, Instant.now(), created.id(), UUID.randomUUID(),
                new PaymentCompletedPayload(UUID.randomUUID(), created.price(), created.currency()));
        String json = objectMapper.writeValueAsString(event);
        kafka.send(EventTopics.PAYMENT, created.id().toString(), json).get(10, TimeUnit.SECONDS);
        kafka.send(EventTopics.PAYMENT, created.id().toString(), json).get(10, TimeUnit.SECONDS);

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        Enrollment updated;
        do {
            updated = store.findById(created.id()).orElseThrow();
            if (updated.status() == EnrollmentStatus.CONFIRMED) break;
            Thread.sleep(100);
        } while (System.nanoTime() < deadline);

        assertEquals(EnrollmentStatus.CONFIRMED, updated.status());
        assertEquals(2, updated.history().size());
    }

    @Test
    void outboxRelayPublishesPendingRowAndMarksItPublished() {
        UUID id = UUID.randomUUID();
        EnrollmentOutboxJpaEntity message = new EnrollmentOutboxJpaEntity(id, EventTopics.ENROLLMENT,
                UUID.randomUUID().toString(), "{}", Instant.now());
        outbox.saveAndFlush(message);

        outboxRelay.publishPending();

        assertNotNull(outbox.findById(id).orElseThrow().getPublishedAt());
    }

    @Test
    void malformedPaymentEventIsPublishedToSamePartitionDlt() throws Exception {
        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "dlt-test-" + UUID.randomUUID());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());

        try (Consumer<String, String> dltConsumer = new KafkaConsumer<>(properties)) {
            dltConsumer.subscribe(List.of(EventTopics.PAYMENT_DLT));
            dltConsumer.poll(Duration.ofMillis(500));
            String key = UUID.randomUUID().toString();
            int sourcePartition = kafka.send(EventTopics.PAYMENT, key, "not-json")
                    .get(10, TimeUnit.SECONDS).getRecordMetadata().partition();

            ConsumerRecord<String, String> deadLetter = null;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (deadLetter == null && System.nanoTime() < deadline) {
                var records = dltConsumer.poll(Duration.ofMillis(200));
                for (ConsumerRecord<String, String> record : records) {
                    if (record.key().equals(key)) { deadLetter = record; break; }
                }
            }
            assertNotNull(deadLetter, "malformed message should be routed to the DLT");
            assertEquals("not-json", deadLetter.value());
            assertEquals(sourcePartition, deadLetter.partition());
        }
    }

    @Test
    void optimisticVersionAllowsOnlyOneConcurrentStateChange() throws Exception {
        Enrollment enrollment = store.save(Enrollment.request(UUID.randomUUID(), UUID.randomUUID(), "Distributed Systems",
                UUID.randomUUID(), new BigDecimal("25000.00"), "KZT", "pm_test_ok", Instant.now()));
        CyclicBarrier loadedByBoth = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> concurrentTransition(enrollment.id(), loadedByBoth, true));
            var second = executor.submit(() -> concurrentTransition(enrollment.id(), loadedByBoth, false));
            boolean firstSucceeded = first.get(20, TimeUnit.SECONDS);
            boolean secondSucceeded = second.get(20, TimeUnit.SECONDS);
            assertNotEquals(firstSucceeded, secondSucceeded);
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean concurrentTransition(UUID id, CyclicBarrier loadedByBoth, boolean confirm) {
        try {
            return Boolean.TRUE.equals(new TransactionTemplate(transactionManager).execute(status -> {
                Enrollment current = store.findById(id).orElseThrow();
                try { loadedByBoth.await(10, TimeUnit.SECONDS); }
                catch (Exception e) { throw new RuntimeException(e); }
                if (confirm) current.confirm(Instant.now(), "PaymentCompleted");
                else current.cancel(kz.kbtu.onlinecourses.enrollment.domain.CancellationReason.STUDENT_CANCELLED, Instant.now(), "STUDENT");
                store.save(current);
                return true;
            }));
        } catch (ObjectOptimisticLockingFailureException expectedConcurrentUpdate) {
            return false;
        }
    }
}
