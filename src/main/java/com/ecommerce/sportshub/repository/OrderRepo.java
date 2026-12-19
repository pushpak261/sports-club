package com.ecommerce.sportshub.repository;

import com.ecommerce.sportshub.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepo extends JpaRepository<Order, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.Optional<Order> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);
}
