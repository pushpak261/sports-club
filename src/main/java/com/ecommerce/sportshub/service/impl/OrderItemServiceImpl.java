package com.ecommerce.sportshub.service.impl;

import com.ecommerce.sportshub.dto.OrderItemDto;
import com.ecommerce.sportshub.dto.OrderRequest;
import com.ecommerce.sportshub.dto.Response;
import com.ecommerce.sportshub.entity.Order;
import com.ecommerce.sportshub.entity.OrderItem;
import com.ecommerce.sportshub.entity.Product;
import com.ecommerce.sportshub.entity.User;
import com.ecommerce.sportshub.enums.OrderStatus;
import com.ecommerce.sportshub.exception.NotFoundException;
import com.ecommerce.sportshub.mapper.EntityDtoMapper;
import com.ecommerce.sportshub.repository.OrderItemRepo;
import com.ecommerce.sportshub.repository.OrderRepo;
import com.ecommerce.sportshub.repository.ProductRepo;
import com.ecommerce.sportshub.service.interf.OrderItemService;
import com.ecommerce.sportshub.service.interf.UserService;
import com.ecommerce.sportshub.specification.OrderItemSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.HashMap;
import com.ecommerce.sportshub.exception.StockConflictException;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderItemServiceImpl implements OrderItemService {

    private final OrderRepo orderRepo;
    private final OrderItemRepo orderItemRepo;
    private final ProductRepo productRepo;
    private final UserService userService;
    private final EntityDtoMapper entityDtoMapper;
    private final com.ecommerce.sportshub.repository.UserRepo users;
    private final com.ecommerce.sportshub.events.OutboxService outbox;

    @Override
    @Transactional
    public Response placeOrder(OrderRequest request) {
        return placeOrder(request, null);
    }


    @Override
    @Transactional
    public Response placeOrder(OrderRequest orderRequest, String key) {
        if (orderRequest == null || orderRequest.getItems() == null || orderRequest.getItems().isEmpty()) {
            throw new IllegalArgumentException("An order must contain at least one item");
        }
        for (var item : orderRequest.getItems()) {
            if (item == null || item.getProductId() == null || item.getProductId() <= 0 || item.getQuantity() <= 0) {
                throw new IllegalArgumentException("Each item needs a positive product ID and quantity");
            }
        }
        User user = userService.getLoginUser();

        // Combine duplicate cart lines, then lock each distinct product in ascending ID order.
        Map<Long, Long> requested = new TreeMap<>();
        for (var line : orderRequest.getItems()) {
            requested.merge(line.getProductId(), (long) line.getQuantity(), Long::sum);
        }

        if (user != null) users.lockForCheckout(user.getId()).orElseThrow(() -> new NotFoundException("Customer not found"));
        String hash = null;
        if (key != null) {
            if (!key.matches("[A-Za-z0-9._-]{1,80}"))
                throw new IllegalArgumentException("Invalid Idempotency-Key");
            hash = sha256(requested.toString());
            var previous = orderRepo.findByCustomerIdAndIdempotencyKey(user.getId(), key);
            if (previous.isPresent()) {
                if (!hash.equals(previous.get().getRequestHash()))
                    throw new StockConflictException("Idempotency key already used for a different cart");
                return receipt(previous.get());
            }
        }
        Map<Long, Product> productMap = new HashMap<>();
        for (var entry : requested.entrySet()) {
            Product product = productRepo.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new NotFoundException("Product not found: " + entry.getKey()));
            if (product.getStock() < entry.getValue()) {
                throw new StockConflictException("Insufficient stock for product " + entry.getKey());
            }
            if (product.getPrice() == null || product.getPrice().signum() < 0) {
                throw new StockConflictException("Product price is unavailable: " + entry.getKey());
            }
            product.setStock(product.getStock() - Math.toIntExact(entry.getValue()));
            productMap.put(entry.getKey(), product);
        }
        // Stock updates and the order commit together. Any rejected line rolls back the cart.
        List<OrderItem> orderItems = orderRequest.getItems().stream().map(orderItemRequest -> {
            Product product = productMap.get(orderItemRequest.getProductId());

            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(product);
            orderItem.setQuantity(orderItemRequest.getQuantity());
            orderItem.setPrice(product.getPrice().multiply(BigDecimal.valueOf(orderItemRequest.getQuantity())));
            orderItem.setStatus(OrderStatus.PENDING);
            orderItem.setStockReserved(true);
            orderItem.setUser(user);
            return orderItem;
        }).toList();

        // The client total is a display value. Persist only the sum of catalog-priced lines.
        BigDecimal totalPrice = orderItems.stream()
                .map(OrderItem::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = new Order();
        order.setOrderItemList(orderItems);
        order.setTotalPrice(totalPrice);
        order.setCustomerId(user == null ? null : user.getId());
        order.setIdempotencyKey(key);
        order.setRequestHash(hash);

        orderItems.forEach(orderItem -> orderItem.setOrder(order));

        orderRepo.save(order);
        outbox.record("ORDER_PLACED", order.getId(), null);
        return receipt(order);
    }

    private Response receipt(Order order) {
        return Response.builder().status(200).message("Order was successfully placed")
                .orderId(order.getId()).orderTotal(order.getTotalPrice()).build();
    }

    private static String sha256(String value) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    @Transactional
    public Response updateOrderItemStatus(Long orderItemId, String status) {
        OrderItem orderItem = orderItemRepo.lockById(orderItemId)
                .orElseThrow(() -> new NotFoundException("Order Item not found"));
        transition(orderItem, OrderStatus.valueOf(status.toUpperCase(java.util.Locale.ROOT)));
        return Response.builder()
                .status(200)
                .message("Order status updated successfully")
                .build();
    }

    @Override
    @Transactional
    public Response cancelItem(Long itemId) {
        var item = orderItemRepo.lockById(itemId).orElseThrow(() -> new NotFoundException("Order item not found"));
        if (!java.util.Objects.equals(item.getUser().getId(), userService.getLoginUser().getId()))
            throw new NotFoundException("Order item not found");
        transition(item, OrderStatus.CANCELLED);
        return Response.builder().status(200).message("Order item cancelled").build();
    }

    private void transition(OrderItem item, OrderStatus target) {
        OrderStatus current = item.getStatus();
        if (current == target) return;
        boolean allowed = switch (current) {
            case PENDING -> target == OrderStatus.CONFIRMED || target == OrderStatus.CANCELLED;
            case CONFIRMED -> target == OrderStatus.SHIPPED || target == OrderStatus.CANCELLED;
            case SHIPPED -> target == OrderStatus.DELIVERED;
            case DELIVERED -> target == OrderStatus.RETURNED;
            default -> false;
        };
        if (!allowed) throw new StockConflictException("Invalid order status transition");
        if (target == OrderStatus.CANCELLED && item.isStockReserved()) {
            var product = productRepo.findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new NotFoundException("Product not found"));
            product.setStock(Math.addExact(product.getStock(), item.getQuantity()));
            item.setStockReserved(false);
        }
        item.setStatus(target);
        outbox.record("ITEM_" + target.name(), item.getOrder().getId(), item.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Response filterOrderItems(OrderStatus status, LocalDateTime startDate, LocalDateTime endDate, Long itemId, Pageable pageable) {
        Specification<OrderItem> spec = Specification.where(OrderItemSpecification.hasStatus(status))
                .and(OrderItemSpecification.createdBetween(startDate, endDate))
                .and(OrderItemSpecification.hasItemId(itemId));

        Page<OrderItem> orderItemPage = orderItemRepo.findAll(spec, pageable);

        if (orderItemPage.isEmpty()) {
            throw new NotFoundException("No Order Found");
        }
        List<OrderItemDto> orderItemDtos = orderItemPage.getContent().stream()
                .map(entityDtoMapper::mapOrderItemToDtoPlusProductAndUser)
                .toList();

        return Response.builder()
                .status(200)
                .orderItemList(orderItemDtos)
                .totalPage(orderItemPage.getTotalPages())
                .totalElement(orderItemPage.getTotalElements())
                .build();
    }
}
