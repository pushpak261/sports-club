package com.ecommerce.sportshub.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Entity
@Table(name = "orders", uniqueConstraints = @UniqueConstraint(name = "uk_checkout_retry", columnNames = {"customer_id", "idempotency_key"}))
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private BigDecimal totalPrice;
    @Column(name = "customer_id")
    private Long customerId;
    @Column(name = "idempotency_key", length = 80)
    private String idempotencyKey;
    @Column(name = "request_hash", length = 64)
    private String requestHash;
    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY,  cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> orderItemList;

    @Column(name = "created_at")
    private final LocalDateTime createdAt = LocalDateTime.now();

    //PAYMENT
}
