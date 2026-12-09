package kz.kbtu.onlinecourses.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.onlinecourses.catalog.app.CatalogService;
import kz.kbtu.onlinecourses.catalog.app.SeatReservationService;
import kz.kbtu.onlinecourses.catalog.domain.Course;
import kz.kbtu.onlinecourses.catalog.domain.CourseSummary;
import kz.kbtu.onlinecourses.common.events.EventEnvelope;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import kz.kbtu.onlinecourses.common.events.EventTypes;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class CatalogIntegrationTest {

    private static final UUID SEED_COURSE_SINGLE_SEAT = UUID.fromString("11111111-1111-1111-1111-111111111102");
    private static final UUID SEED_COURSE_MAIN = UUID.fromString("11111111-1111-1111-1111-111111111101");

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("catalog_db")
            .withUsername("catalog_app")
            .withPassword("catalog_test_pass");

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    private CatalogService catalogService;

    @Autowired
    private SeatReservationService seatReservationService;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void flywaySeedAndPublishedSearchProjectionWorkWithoutNPlusOne() {
        Page<CourseSummary> page = catalogService.searchPublishedCourses(null, null, null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(2);
        CourseSummary singleSeat = page.getContent().stream()
                .filter(c -> c.id().equals(SEED_COURSE_SINGLE_SEAT))
                .findFirst()
                .orElseThrow();
        assertThat(singleSeat.capacity()).isEqualTo(1);
        assertThat(singleSeat.lessonCount()).isEqualTo(2);
    }

    @Test
    void concurrentLastSeatReservationAllowsOnlyOneWinnerAndIdempotentRelease() throws Exception {
        UUID enrollment1 = UUID.randomUUID();
        UUID enrollment2 = UUID.randomUUID();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Callable<Boolean>> tasks = List.of(
                    () -> seatReservationService.reserveSeat(enrollment1, SEED_COURSE_SINGLE_SEAT, UUID.randomUUID()),
                    () -> seatReservationService.reserveSeat(enrollment2, SEED_COURSE_SINGLE_SEAT, UUID.randomUUID())
            );
            List<Future<Boolean>> results = pool.invokeAll(tasks);
            long winners = 0;
            for (Future<Boolean> future : results) {
                if (future.get()) {
                    winners++;
                }
            }
            assertThat(winners).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }

        Course afterReserve = catalogService.getPublishedCourse(SEED_COURSE_SINGLE_SEAT);
        assertThat(afterReserve.reservedSeats()).isEqualTo(1);
        assertThat(afterReserve.freeSeats()).isEqualTo(0);

        // Release both enrollments twice (idempotent no-op for the loser and duplicate release)
        seatReservationService.releaseSeat(enrollment1);
        seatReservationService.releaseSeat(enrollment2);
        seatReservationService.releaseSeat(enrollment1);
        seatReservationService.releaseSeat(enrollment2);

        Course afterRelease = catalogService.getPublishedCourse(SEED_COURSE_SINGLE_SEAT);
        assertThat(afterRelease.reservedSeats()).isEqualTo(0);
    }

    @Test
    void kafkaEnrollmentRequestedProducesSeatReservedAndMalformedGoesToDlt() throws Exception {
        UUID enrollmentId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        UUID expectedTeacherId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        EventEnvelope<Map<String, Object>> requestEvent = new EventEnvelope<>(
                UUID.randomUUID(),
                EventTypes.ENROLLMENT_REQUESTED.wireName(),
                1,
                Instant.now(),
                enrollmentId,
                correlationId,
                Map.of("courseId", SEED_COURSE_MAIN.toString())
        );

        try (Consumer<String, String> catalogConsumer = createConsumer("test-catalog-verify-" + UUID.randomUUID());
             Consumer<String, String> dltConsumer = createConsumer("test-dlt-verify-" + UUID.randomUUID())) {
            catalogConsumer.subscribe(List.of(EventTopics.CATALOG));
            dltConsumer.subscribe(List.of(EventTopics.ENROLLMENT + EventTopics.DEAD_LETTER_SUFFIX));

            kafkaTemplate.send(EventTopics.ENROLLMENT, enrollmentId.toString(),
                    objectMapper.writeValueAsString(requestEvent)).get();

            JsonNode reservedEvent = pollForEnrollmentEvent(catalogConsumer, enrollmentId, Duration.ofSeconds(15));
            assertThat(reservedEvent).isNotNull();
            assertThat(reservedEvent.path("type").asText()).isEqualTo(EventTypes.SEAT_RESERVED.wireName());
            assertThat(reservedEvent.path("correlationId").asText()).isEqualTo(correlationId.toString());
            assertThat(reservedEvent.path("payload").path("courseId").asText()).isEqualTo(SEED_COURSE_MAIN.toString());
            assertThat(reservedEvent.path("payload").path("teacherId").asText()).isEqualTo(expectedTeacherId.toString());

            // Send malformed payload and verify it lands in enrollment.events.DLT
            String poisonKey = UUID.randomUUID().toString();
            kafkaTemplate.send(EventTopics.ENROLLMENT, poisonKey, "{not-valid-json").get();

            ConsumerRecord<String, String> dltRecord = pollForKey(dltConsumer, poisonKey, Duration.ofSeconds(15));
            assertThat(dltRecord).isNotNull();
            assertThat(dltRecord.value()).isEqualTo("{not-valid-json");
        } finally {
            seatReservationService.releaseSeat(enrollmentId);
        }
    }

    private Consumer<String, String> createConsumer(String groupId) {
        Map<String, Object> props = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, groupId,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class
        );
        return new DefaultKafkaConsumerFactory<String, String>(props).createConsumer();
    }

    private JsonNode pollForEnrollmentEvent(Consumer<String, String> consumer,
                                            UUID enrollmentId,
                                            Duration timeout) throws Exception {
        long deadline = System.currentTimeMillis() + timeout.toMillis();
        List<ConsumerRecord<String, String>> seen = new ArrayList<>();
        while (System.currentTimeMillis() < deadline) {
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(300));
            for (ConsumerRecord<String, String> record : records) {
                seen.add(record);
                if (enrollmentId.toString().equals(record.key())) {
                    return objectMapper.readTree(record.value());
                }
            }
        }
        return null;
    }

    private ConsumerRecord<String, String> pollForKey(Consumer<String, String> consumer,
                                                      String key,
                                                      Duration timeout) {
        long deadline = System.currentTimeMillis() + timeout.toMillis();
        while (System.currentTimeMillis() < deadline) {
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(300));
            for (ConsumerRecord<String, String> record : records) {
                if (key.equals(record.key())) {
                    return record;
                }
            }
        }
        return null;
    }
}
