package kz.kbtu.onlinecourses.catalog.infra.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import kz.kbtu.onlinecourses.catalog.infra.config.CatalogProperties;
import kz.kbtu.onlinecourses.common.events.EventTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class CatalogKafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(CatalogKafkaConfig.class);

    @Bean
    NewTopic catalogEventsTopic(CatalogProperties props) {
        return TopicBuilder.name(EventTopics.CATALOG)
                .partitions(props.kafkaPartitions())
                .replicas(props.kafkaReplicas())
                .build();
    }

    @Bean
    NewTopic catalogEventsDltTopic(CatalogProperties props) {
        return TopicBuilder.name(EventTopics.CATALOG + EventTopics.DEAD_LETTER_SUFFIX)
                .partitions(props.kafkaPartitions())
                .replicas(props.kafkaReplicas())
                .build();
    }

    @Bean
    NewTopic enrollmentEventsTopic(CatalogProperties props) {
        return TopicBuilder.name(EventTopics.ENROLLMENT)
                .partitions(props.kafkaPartitions())
                .replicas(props.kafkaReplicas())
                .build();
    }

    @Bean
    NewTopic enrollmentEventsDltTopic(CatalogProperties props) {
        return TopicBuilder.name(EventTopics.ENROLLMENT + EventTopics.DEAD_LETTER_SUFFIX)
                .partitions(props.kafkaPartitions())
                .replicas(props.kafkaReplicas())
                .build();
    }

    @Bean
    NewTopic paymentEventsTopic(CatalogProperties props) {
        return TopicBuilder.name(EventTopics.PAYMENT)
                .partitions(props.kafkaPartitions())
                .replicas(props.kafkaReplicas())
                .build();
    }

    @Bean
    NewTopic paymentEventsDltTopic(CatalogProperties props) {
        return TopicBuilder.name(EventTopics.PAYMENT + EventTopics.DEAD_LETTER_SUFFIX)
                .partitions(props.kafkaPartitions())
                .replicas(props.kafkaReplicas())
                .build();
    }

    @Bean
    DefaultErrorHandler catalogKafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate,
                                                 CatalogProperties props,
                                                 MeterRegistry meterRegistry) {
        Counter dltCounter = Counter.builder("dlt_messages_total")
                .description("Messages routed to dead-letter topics by catalog-service")
                .register(meterRegistry);

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, exception) -> {
                    dltCounter.increment();
                    String dltTopic = record.topic() + EventTopics.DEAD_LETTER_SUFFIX;
                    log.warn("Routing failed message from topic={} partition={} offset={} to {}",
                            record.topic(), record.partition(), record.offset(), dltTopic, exception);
                    return new TopicPartition(dltTopic, record.partition());
                }
        );

        long retries = Math.max(0L, props.kafkaRetryMaxAttempts() - 1L);
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                recoverer,
                new FixedBackOff(props.kafkaRetryBackoffMs(), retries)
        );
        errorHandler.addNotRetryableExceptions(
                DeserializationException.class,
                JsonProcessingException.class,
                IllegalArgumentException.class
        );
        return errorHandler;
    }
}
