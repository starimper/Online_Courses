package kz.kbtu.onlinecourses.enrollment.infra.kafka;

import kz.kbtu.onlinecourses.common.events.EventTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class EnrollmentKafkaConfiguration {
    private static final int PARTITIONS = 3;

    @Bean NewTopic enrollmentTopic() { return topic(EventTopics.ENROLLMENT); }
    @Bean NewTopic enrollmentDlt() { return topic(EventTopics.ENROLLMENT_DLT); }
    @Bean NewTopic catalogTopic() { return topic(EventTopics.CATALOG); }
    @Bean NewTopic catalogDlt() { return topic(EventTopics.CATALOG_DLT); }
    @Bean NewTopic paymentTopic() { return topic(EventTopics.PAYMENT); }
    @Bean NewTopic paymentDlt() { return topic(EventTopics.PAYMENT_DLT); }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler enrollmentKafkaErrorHandler(KafkaTemplate<String, String> kafka, MeterRegistry meters) {
        Counter dltCounter = Counter.builder("dlt_messages_total").description("Messages sent to Kafka DLT")
                .tag("service", "enrollment").register(meters);
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafka,
                (record, exception) -> {
                    dltCounter.increment();
                    return new TopicPartition(record.topic() + EventTopics.DEAD_LETTER_SUFFIX, record.partition());
                });
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1_000L, 2L));
        handler.addNotRetryableExceptions(MalformedEnrollmentEventException.class);
        return handler;
    }
}
