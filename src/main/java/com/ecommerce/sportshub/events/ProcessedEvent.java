package com.ecommerce.sportshub.events;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "processed_order_events")
@Getter @Setter
public class ProcessedEvent {
    @Id @Column(length = 36)
    private String id;
    @Column(nullable = false, length = 40)
    private String type;
    @Column(nullable = false)
    private Long orderId;
    private Long itemId;
}
