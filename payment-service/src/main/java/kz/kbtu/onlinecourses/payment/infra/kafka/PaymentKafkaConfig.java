package kz.kbtu.onlinecourses.payment.infra.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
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
public class PaymentKafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(PaymentKafkaConfig.class);

    @Bean
    NewTopic paymentTopic(PaymentKafkaProperties p) {
        return topic(EventTopics.PAYMENT, p);
    }

    @Bean
    NewTopic enrollmentTopic(PaymentKafkaProperties p) {
        return topic(EventTopics.ENROLLMENT, p);
    }

    @Bean
    NewTopic catalogTopic(PaymentKafkaProperties p) {
        return topic(EventTopics.CATALOG, p);
    }

    @Bean
    NewTopic paymentDlt(PaymentKafkaProperties p) {
        return topic(EventTopics.PAYMENT_DLT, p);
    }

    @Bean
    NewTopic enrollmentDlt(PaymentKafkaProperties p) {
        return topic(EventTopics.ENROLLMENT_DLT, p);
    }

    @Bean
    NewTopic catalogDlt(PaymentKafkaProperties p) {
        return topic(EventTopics.CATALOG_DLT, p);
    }

    private NewTopic topic(String name, PaymentKafkaProperties p) {
        return TopicBuilder.name(name).partitions(p.partitions()).replicas(p.replicas()).build();
    }

    @Bean
    DefaultErrorHandler paymentKafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate,
                                                 PaymentKafkaProperties props,
                                                 MeterRegistry meterRegistry) {
        Counter dltCounter = Counter.builder("dlt_messages_total")
                .description("Messages routed to dead-letter topics by payment-service")
                .register(meterRegistry);

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, ex) -> {
                    dltCounter.increment();
                    String dlt = record.topic() + EventTopics.DEAD_LETTER_SUFFIX;
                    log.warn("Sending record topic={} offset={} to {}", record.topic(), record.offset(), dlt, ex);
                    return new TopicPartition(dlt, record.partition());
                });

        long retries = props.retryMaxAttempts() - 1L;
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer,
                new FixedBackOff(props.retryBackoffMs(), retries));

        handler.addNotRetryableExceptions(
                DeserializationException.class,
                JsonProcessingException.class,
                IllegalArgumentException.class);
        return handler;
    }
}