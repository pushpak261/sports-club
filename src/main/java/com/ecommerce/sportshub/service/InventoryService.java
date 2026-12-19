package com.ecommerce.sportshub.service;

import com.ecommerce.sportshub.exception.NotFoundException;
import com.ecommerce.sportshub.repository.ProductRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InventoryService {
    private final ProductRepo products;
    public record Stock(Long productId, int available) {}

    @Transactional(readOnly = true)
    public Stock get(Long id) {
        var product = products.findById(id).orElseThrow(() -> new NotFoundException("Product not found: " + id));
        return new Stock(id, product.getStock());
    }

    @Transactional
    public Stock set(Long id, int quantity) {
        if (quantity < 0) throw new IllegalArgumentException("Stock cannot be negative");
        var product = products.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Product not found: " + id));
        product.setStock(quantity);
        return new Stock(id, quantity);
    }
}
