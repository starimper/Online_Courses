package kz.kbtu.onlinecourses.payment.infra.config;

import kz.kbtu.onlinecourses.payment.app.PaymentProperties;
import kz.kbtu.onlinecourses.payment.infra.kafka.PaymentKafkaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({PaymentProperties.class, PaymentKafkaProperties.class})
public class PaymentConfig {}