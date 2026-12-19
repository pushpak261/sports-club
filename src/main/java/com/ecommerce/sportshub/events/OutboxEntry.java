package com.ecommerce.sportshub.events;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "order_outbox", indexes = @Index(name = "idx_outbox_pending", columnList = "published_at,created_at"))
@Getter @Setter
public class OutboxEntry {
    @Id @Column(length = 36)
    private String id;
    @Column(nullable = false, length = 40)
    private String type;
    @Column(nullable = false)
    private Long orderId;
    private Long itemId;
    @Column(nullable = false)
    private Instant createdAt;
    private Instant publishedAt;

    public OrderEvent event() {
        return new OrderEvent(id, type, orderId, itemId);
    }
}
