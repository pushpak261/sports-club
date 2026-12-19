package com.ecommerce.sportshub.events;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EventProjection {
    private final ProcessedEventRepository events;

    // Kafka partitions are keyed by order ID; repeated deliveries have the same event ID.
    @Transactional
    public void accept(OrderEvent event) {
        if (events.existsById(event.eventId())) return;
        var row = new ProcessedEvent();
        row.setId(event.eventId());
        row.setType(event.type());
        row.setOrderId(event.orderId());
        row.setItemId(event.itemId());
        events.save(row);
    }
}
