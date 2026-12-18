package com.ecommerce.sportshub.service.impl;

import com.ecommerce.sportshub.dto.OrderItemRequest;
import com.ecommerce.sportshub.dto.OrderRequest;
import com.ecommerce.sportshub.entity.Order;
import com.ecommerce.sportshub.entity.Product;
import com.ecommerce.sportshub.entity.User;
import com.ecommerce.sportshub.exception.NotFoundException;
import com.ecommerce.sportshub.mapper.EntityDtoMapper;
import com.ecommerce.sportshub.repository.OrderItemRepo;
import com.ecommerce.sportshub.repository.OrderRepo;
import com.ecommerce.sportshub.repository.ProductRepo;
import com.ecommerce.sportshub.service.interf.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderItemServiceImplTest {

    @Mock private OrderRepo orderRepo;
    @Mock private OrderItemRepo orderItemRepo;
    @Mock private ProductRepo productRepo;
    @Mock private UserService userService;
    @Mock private EntityDtoMapper entityDtoMapper;
    @InjectMocks private OrderItemServiceImpl service;

    @Test
    void retrievesTenDistinctProductsInOneRepositoryCallAndComputesTotal() {
        List<OrderItemRequest> items = LongStream.rangeClosed(1, 10)
                .mapToObj(id -> item(id, 2)).toList();
        List<Product> products = LongStream.rangeClosed(1, 10)
                .mapToObj(id -> product(id, "12.50")).toList();
        Set<Long> ids = Set.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L);
        when(userService.getLoginUser()).thenReturn(new User());
        when(productRepo.findAllById(ids)).thenReturn(products);

        OrderRequest request = request(items);
        request.setTotalPrice(new BigDecimal("1.00"));

        assertEquals(200, service.placeOrder(request).getStatus());
        verify(productRepo, times(1)).findAllById(ids);
        verifyNoMoreInteractions(productRepo);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepo).save(orderCaptor.capture());
        Order order = orderCaptor.getValue();
        assertEquals(0, new BigDecimal("250.00").compareTo(order.getTotalPrice()));
        assertEquals(10, order.getOrderItemList().size());
        assertTrue(order.getOrderItemList().stream().allMatch(i -> i.getOrder() == order));
    }

    @Test
    void rejectsMissingProductsWithoutSavingOrder() {
        when(userService.getLoginUser()).thenReturn(new User());
        when(productRepo.findAllById(Set.of(99L))).thenReturn(List.of());
        assertThrows(NotFoundException.class,
                () -> service.placeOrder(request(List.of(item(99L, 1)))));
        verifyNoInteractions(orderRepo);
    }

    @Test
    void rejectsEmptyOrderBeforeAccessingRepositories() {
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(request(List.of())));
        verifyNoInteractions(productRepo, orderRepo);
    }

    @Test
    void rejectsNonPositiveQuantityBeforeAccessingRepositories() {
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(request(List.of(item(1L, 0)))));
        verifyNoInteractions(productRepo, orderRepo);
    }

    private static OrderRequest request(List<OrderItemRequest> items) {
        OrderRequest request = new OrderRequest();
        request.setItems(items);
        return request;
    }

    private static OrderItemRequest item(long id, int quantity) {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(id);
        item.setQuantity(quantity);
        return item;
    }

    private static Product product(long id, String price) {
        Product product = new Product();
        product.setId(id);
        product.setPrice(new BigDecimal(price));
        return product;
    }
}
