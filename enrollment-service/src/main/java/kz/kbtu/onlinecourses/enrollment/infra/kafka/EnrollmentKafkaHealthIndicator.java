package kz.kbtu.onlinecourses.enrollment.infra.kafka;

import kz.kbtu.onlinecourses.common.events.EventTopics;
import org.apache.kafka.common.PartitionInfo;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("kafkaHealthIndicator")
public class EnrollmentKafkaHealthIndicator implements HealthIndicator {
    private final KafkaTemplate<String, String> kafka;

    public EnrollmentKafkaHealthIndicator(KafkaTemplate<String, String> kafka) { this.kafka = kafka; }

    @Override
    public Health health() {
        try {
            List<PartitionInfo> partitions = kafka.partitionsFor(EventTopics.ENROLLMENT);
            return partitions.isEmpty() ? Health.down().withDetail("topic", EventTopics.ENROLLMENT).build()
                    : Health.up().withDetail("topic", EventTopics.ENROLLMENT).build();
        } catch (RuntimeException unavailable) {
            return Health.down(unavailable).withDetail("topic", EventTopics.ENROLLMENT).build();
        }
    }
}
