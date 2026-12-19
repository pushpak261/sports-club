package com.ecommerce.sportshub.controller;

import com.ecommerce.sportshub.service.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/product/{id}/stock")
@RequiredArgsConstructor
public class InventoryController {
    private final InventoryService inventory;

    @GetMapping
    public InventoryService.Stock get(@PathVariable("id") Long id) {
        return inventory.get(id);
    }

    @PutMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public InventoryService.Stock set(@PathVariable("id") Long id, @RequestParam("quantity") int quantity) {
        return inventory.set(id, quantity);
    }
}
