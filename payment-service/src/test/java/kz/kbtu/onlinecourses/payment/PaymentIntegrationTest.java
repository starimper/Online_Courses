package kz.kbtu.onlinecourses.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.common.events.EnrollmentRequestedPayload;
import kz.kbtu.onlinecourses.common.events.EventEnvelope;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import kz.kbtu.onlinecourses.payment.domain.Payment;
import kz.kbtu.onlinecourses.payment.domain.PaymentRepository;
import kz.kbtu.onlinecourses.payment.domain.PaymentStatus;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class PaymentIntegrationTest {

    private static final Duration WAIT = Duration.ofSeconds(30);

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("payment_db")
            .withUsername("payment_app")
            .withPassword("payment_test_pass");

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired KafkaTemplate<String, String> kafkaTemplate;
    @Autowired ObjectMapper objectMapper;
    @Autowired PaymentRepository payments;


    @Test
    void seatFirstThenIntent_completesPaymentAndPublishesEvent() throws Exception {
        UUID enrollmentId = UUID.randomUUID();

        sendSeatReserved(enrollmentId);
        sendEnrollmentRequested(enrollmentId, "pm_test_ok");

        JsonNode event = awaitJson(EventTopics.PAYMENT, enrollmentId, EventTypes.PAYMENT_COMPLETED.wireName());
        assertThat(event.path("version").asInt()).isEqualTo(1);
        assertThat(event.path("payload").path("amount").decimalValue()).isEqualByComparingTo("100.00");

        Payment saved = payments.findByEnrollmentId(enrollmentId).orElseThrow();
        assertThat(saved.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(saved.attempts()).hasSize(1);
    }

    @Test
    void declinedCard_publishesPaymentFailed() throws Exception {
        UUID enrollmentId = UUID.randomUUID();

        sendEnrollmentRequested(enrollmentId, "pm_test_declined");
        sendSeatReserved(enrollmentId);

        JsonNode event = awaitJson(EventTopics.PAYMENT, enrollmentId, EventTypes.PAYMENT_FAILED.wireName());
        assertThat(event.path("payload").path("failureCode").asText()).isEqualTo("CARD_DECLINED");
        assertThat(payments.findByEnrollmentId(enrollmentId).orElseThrow().status())
                .isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void concurrentIntentAndSeatFacts_createOnePaymentAndChargeOnce() throws Exception {
        UUID enrollmentId = UUID.randomUUID();
        CompletableFuture<Void> intent = CompletableFuture.runAsync(() -> {
            try {
                sendEnrollmentRequested(enrollmentId, "pm_test_ok");
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            }
        });
        CompletableFuture<Void> seat = CompletableFuture.runAsync(() -> {
            try {
                sendSeatReserved(enrollmentId);
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            }
        });
        CompletableFuture.allOf(intent, seat).get();

        JsonNode event = awaitJson(EventTopics.PAYMENT, enrollmentId, EventTypes.PAYMENT_COMPLETED.wireName());
        assertThat(event.path("enrollmentId").asText()).isEqualTo(enrollmentId.toString());

        Payment saved = payments.findByEnrollmentId(enrollmentId).orElseThrow();
        assertThat(saved.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(saved.isIntentReceived()).isTrue();
        assertThat(saved.isSeatReserved()).isTrue();
        assertThat(saved.attempts()).hasSize(1);
    }

    @Test
    void brokenMessage_goesToDeadLetterTopic() throws Exception {
        UUID key = UUID.randomUUID();

        kafkaTemplate.send(EventTopics.ENROLLMENT, key.toString(), "this is not json").get();

        ConsumerRecord<String, String> dead = awaitRecord(EventTopics.ENROLLMENT_DLT, key, null);
        assertThat(dead.value()).isEqualTo("this is not json");
    }


    private void sendEnrollmentRequested(UUID enrollmentId, String paymentMethod) throws Exception {
        EnrollmentRequestedPayload payload = new EnrollmentRequestedPayload(UUID.randomUUID(), UUID.randomUUID(),
                "Java Basics", UUID.randomUUID(), new BigDecimal("100.00"), "KZT", paymentMethod);
        send(EventTopics.ENROLLMENT, EventTypes.ENROLLMENT_REQUESTED, enrollmentId, payload);
    }

    private void sendSeatReserved(UUID enrollmentId) throws Exception {
        send(EventTopics.CATALOG, EventTypes.SEAT_RESERVED, enrollmentId, Map.of("courseId", UUID.randomUUID()));
    }

    private void send(String topic, EventTypes type, UUID enrollmentId, Object payload) throws Exception {
        EventEnvelope<Object> envelope = new EventEnvelope<>(UUID.randomUUID(), type.wireName(), 1,
                Instant.now(), enrollmentId, UUID.randomUUID(), payload);
        kafkaTemplate.send(topic, enrollmentId.toString(), objectMapper.writeValueAsString(envelope)).get();
    }


    private JsonNode awaitJson(String topic, UUID key, String type) throws Exception {
        return objectMapper.readTree(awaitRecord(topic, key, type).value());
    }

    private ConsumerRecord<String, String> awaitRecord(String topic, UUID key, String type) throws Exception {
        try (Consumer<String, String> consumer = newConsumer()) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + WAIT.toMillis();
            while (System.currentTimeMillis() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (!key.toString().equals(record.key())) {
                        continue;
                    }
                    if (type == null || type.equals(objectMapper.readTree(record.value()).path("type").asText())) {
                        return record;
                    }
                }
            }
        }
        throw new AssertionError("No record with key " + key + " and type " + type + " in " + topic);
    }

    private Consumer<String, String> newConsumer() {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return new DefaultKafkaConsumerFactory<>(config, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
    }
}
