package com.ecommerce.sportshub.repository;

import com.ecommerce.sportshub.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OrderItemRepo extends JpaRepository<OrderItem, Long>, JpaSpecificationExecutor<OrderItem> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select i from OrderItem i where i.id = :id")
    java.util.Optional<OrderItem> lockById(@org.springframework.data.repository.query.Param("id") Long id);

}
