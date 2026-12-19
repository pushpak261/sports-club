package com.ecommerce.sportshub.service.impl;

import com.ecommerce.sportshub.dto.OrderItemRequest;
import com.ecommerce.sportshub.dto.OrderRequest;
import com.ecommerce.sportshub.entity.Order;
import com.ecommerce.sportshub.entity.Product;
import com.ecommerce.sportshub.exception.NotFoundException;
import com.ecommerce.sportshub.mapper.EntityDtoMapper;
import com.ecommerce.sportshub.repository.OrderItemRepo;
import com.ecommerce.sportshub.repository.OrderRepo;
import com.ecommerce.sportshub.repository.ProductRepo;
import com.ecommerce.sportshub.service.interf.UserService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import com.ecommerce.sportshub.exception.StockConflictException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CheckoutTest {
    private final OrderRepo orders = mock(OrderRepo.class);
    private final ProductRepo products = mock(ProductRepo.class);
    private final OrderItemServiceImpl service = new OrderItemServiceImpl(
            orders, mock(OrderItemRepo.class), products, mock(UserService.class), mock(EntityDtoMapper.class), mock(com.ecommerce.sportshub.repository.UserRepo.class), mock(com.ecommerce.sportshub.events.OutboxService.class));

    private OrderRequest cart(int... quantities) {
        var request = new OrderRequest();
        request.setTotalPrice(new BigDecimal("0.01"));
        request.setItems(java.util.Arrays.stream(quantities).mapToObj(quantity -> {
            var line = new OrderItemRequest();
            line.setProductId(7L);
            line.setQuantity(quantity);
            return line;
        }).toList());
        return request;
    }

    @Test
    void repeatedProductUsesOneLookupAndCatalogPriceForEveryLine() {
        var product = new Product();
        product.setId(7L);
        product.setPrice(new BigDecimal("12.35"));
        product.setStock(3);
        when(products.findByIdForUpdate(7L)).thenReturn(Optional.of(product));
        service.placeOrder(cart(2, 1));

        var saved = ArgumentCaptor.forClass(Order.class);
        verify(orders).save(saved.capture());
        verify(products).findByIdForUpdate(7L);
        assertEquals(0, product.getStock());
        verifyNoMoreInteractions(products);
        assertEquals(new BigDecimal("37.05"), saved.getValue().getTotalPrice());
        assertEquals(2, saved.getValue().getOrderItemList().size());
        saved.getValue().getOrderItemList().forEach(line -> assertSame(saved.getValue(), line.getOrder()));
    }

    @Test
    void invalidLinesFailBeforeDatabaseAccess() {
        for (var request : List.of(new OrderRequest(), cart(), cart(1, 0), cart(-1))) {
            assertThrows(IllegalArgumentException.class, () -> service.placeOrder(request));
        }
        verifyNoInteractions(products, orders);
    }

    @Test
    void unavailableProductCannotCreateAnOrder() {
        when(products.findByIdForUpdate(7L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.placeOrder(cart(1)));
        verifyNoInteractions(orders);
    }
    @Test
    void duplicateLinesCannotBypassStockLimit() {
        var product = new Product();
        product.setStock(3);
        product.setPrice(BigDecimal.TEN);
        when(products.findByIdForUpdate(7L)).thenReturn(Optional.of(product));
        assertThrows(StockConflictException.class, () -> service.placeOrder(cart(2, 2)));
        assertEquals(3, product.getStock());
        verifyNoInteractions(orders);
    }
}
