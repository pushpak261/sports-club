package com.ecommerce.sportshub.config;

import com.ecommerce.sportshub.events.OutboxRepository;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.*;

@Configuration
public class OrderMetrics {
    @Bean
    MeterBinder orderOutboxMetrics(OutboxRepository outbox) {
        return registry -> io.micrometer.core.instrument.Gauge.builder(
                "sportshub.outbox.pending", outbox, OutboxRepository::countByPublishedAtIsNull)
                .description("Committed order events awaiting Kafka acknowledgment").register(registry);
    }
}
