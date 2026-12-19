package com.ecommerce.sportshub.events;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxService {
    private final OutboxRepository entries;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String type, Long orderId, Long itemId) {
        var entry = new OutboxEntry();
        entry.setId(UUID.randomUUID().toString());
        entry.setType(type);
        entry.setOrderId(orderId);
        entry.setItemId(itemId);
        entry.setCreatedAt(Instant.now());
        entries.save(entry);
    }
}
