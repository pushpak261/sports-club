package com.ecommerce.sportshub.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.apache.kafka.clients.admin.NewTopic;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "sports.events.enabled", havingValue = "true")
@RequiredArgsConstructor
public class KafkaOrderPipeline {
    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper json;
    private final EventProjection projection;

    @Bean
    NewTopic orderEvents() {
        return TopicBuilder.name("sportshub.orders.v1").partitions(3).replicas(1).build();
    }

    // Lock one row at a time. Acknowledgment precedes DB commit; retries can deliver duplicates.
    @Scheduled(fixedDelayString = "${sports.events.poll-ms:500}")
    @Transactional(rollbackFor = Exception.class)
    public void publish() throws Exception {
        var batch = outbox.pending(PageRequest.of(0, 1));
        if (batch.isEmpty()) return;
        var row = batch.getFirst();
        kafka.send("sportshub.orders.v1", row.getOrderId().toString(),
                json.writeValueAsString(row.event())).get(5, TimeUnit.SECONDS);
        row.setPublishedAt(Instant.now());
    }

    @KafkaListener(topics = "sportshub.orders.v1", groupId = "sportshub-order-projection")
    public void receive(String payload) throws Exception {
        projection.accept(json.readValue(payload, OrderEvent.class));
    }
}
