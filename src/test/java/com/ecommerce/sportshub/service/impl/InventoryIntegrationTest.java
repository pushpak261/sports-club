package com.ecommerce.sportshub.service.impl;

import com.ecommerce.sportshub.events.*;
import com.ecommerce.sportshub.dto.OrderItemRequest;
import com.ecommerce.sportshub.dto.OrderRequest;
import com.ecommerce.sportshub.entity.Product;
import com.ecommerce.sportshub.entity.User;
import com.ecommerce.sportshub.enums.UserRole;
import com.ecommerce.sportshub.exception.StockConflictException;
import com.ecommerce.sportshub.mapper.EntityDtoMapper;
import com.ecommerce.sportshub.repository.*;
import com.ecommerce.sportshub.service.InventoryService;
import com.ecommerce.sportshub.service.interf.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest(showSql = false, properties = {
        "spring.datasource.url=${SPORTSHUB_TEST_DB_URL:jdbc:h2:mem:checkout;MODE=MySQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${SPORTSHUB_TEST_DB_USER:sa}",
        "spring.datasource.password=${SPORTSHUB_TEST_DB_PASSWORD:}",
        "spring.datasource.driver-class-name=${SPORTSHUB_TEST_DRIVER:org.h2.Driver}",
        "spring.jpa.database-platform=${SPORTSHUB_TEST_DIALECT:org.hibernate.dialect.H2Dialect}",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never",
        "spring.main.lazy-initialization=false",
        "spring.jpa.properties.hibernate.cache.use_second_level_cache=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({OrderItemServiceImpl.class, InventoryService.class, OutboxService.class, EventProjection.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class InventoryIntegrationTest {
    @Autowired OutboxRepository outbox;
    @Autowired ProcessedEventRepository projected;
    @Autowired EventProjection projection;
    @Autowired ProductRepo products;
    @Autowired OrderRepo orders;
    @Autowired OrderItemRepo items;
    @Autowired UserRepo users;
    @Autowired OrderItemServiceImpl checkout;
    @Autowired InventoryService inventory;
    @MockBean UserService userService;
    @MockBean EntityDtoMapper mapper;

    @BeforeEach
    void reset() {
        projected.deleteAll();
        outbox.deleteAll();
        orders.deleteAll();
        products.deleteAll();
        users.deleteAll();
        var user = users.saveAndFlush(User.builder().name("Customer")
                .email("customer@example.test").password("test-only")
                .phoneNumber("0000000000").role(UserRole.USER).build());
        when(userService.getLoginUser()).thenReturn(user);
    }

    private Long product(int stock) {
        var product = new Product();
        product.setName("Training ball");
        product.setPrice(new BigDecimal("12.35"));
        product.setStock(stock);
        return products.saveAndFlush(product).getId();
    }

    private OrderItemRequest line(Long productId, int quantity) {
        var line = new OrderItemRequest();
        line.setProductId(productId);
        line.setQuantity(quantity);
        return line;
    }

    private OrderRequest cart(OrderItemRequest... lines) {
        var request = new OrderRequest();
        request.setItems(List.of(lines));
        request.setTotalPrice(new BigDecimal("0.01"));
        return request;
    }

    @Test
    void concurrentCheckoutNeverOversells() throws Exception {
        long id = product(10);
        var customers = new ArrayList<User>();
        for (int i = 0; i < 8; i++) customers.add(users.saveAndFlush(User.builder()
                .name("Buyer " + i).email("buyer" + i + "@example.test")
                .phoneNumber("0000000000").password("test-only").role(UserRole.USER).build()));
        var current = new ThreadLocal<User>();
        when(userService.getLoginUser()).thenAnswer(invocation -> current.get());
        var pool = Executors.newFixedThreadPool(8);
        var start = new CountDownLatch(1);
        try {
            var attempts = new ArrayList<Future<Boolean>>();
            for (int i = 0; i < 40; i++) {
                var customer = customers.get(i % customers.size());
                attempts.add(pool.submit(() -> {
                    current.set(customer);
                    start.await();
                    try {
                        checkout.placeOrder(cart(line(id, 1)));
                        return true;
                    } catch (StockConflictException expected) {
                        return false;
                    }
                }));
            }
            start.countDown();
            int accepted = 0;
            for (var attempt : attempts) if (attempt.get(30, TimeUnit.SECONDS)) accepted++;
            assertEquals(10, accepted);
            assertEquals(0, inventory.get(id).available());
            assertEquals(10, orders.count());
            assertEquals(10, items.count());
            assertEquals(10, outbox.count());
            assertTrue(orders.findAll().stream().allMatch(o -> o.getTotalPrice().compareTo(new BigDecimal("12.35")) == 0));
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
        }
    }

    @Test
    void rejectedCartRollsBackEarlierStockUpdate() {
        long available = product(5);
        long unavailable = product(0);
        assertThrows(StockConflictException.class,
                () -> checkout.placeOrder(cart(line(available, 2), line(unavailable, 1))));
        assertEquals(5, inventory.get(available).available());
        assertEquals(0, inventory.get(unavailable).available());
        assertEquals(0, orders.count());
        assertEquals(0, items.count());
        assertEquals(0, outbox.count());
    }

    @Test
    void duplicateLinesAndStockAdjustmentsUsePersistedInventory() {
        long id = product(0);
        inventory.set(id, 3);
        assertThrows(StockConflictException.class, () -> checkout.placeOrder(cart(line(id, 2), line(id, 2))));
        assertEquals(3, inventory.get(id).available());
        assertThrows(IllegalArgumentException.class, () -> inventory.set(id, -1));
        checkout.placeOrder(cart(line(id, 2), line(id, 1)));
        assertEquals(0, inventory.get(id).available());
        assertEquals(1, orders.count());
        assertEquals(2, items.count());
    }

    @Test
    void retryAndCancellationDoNotDoubleReserveOrRestock() {
        long id = product(4);
        var request = cart(line(id, 2));
        var first = checkout.placeOrder(request, "client-123");
        var retry = checkout.placeOrder(request, "client-123");
        assertEquals(first.getOrderId(), retry.getOrderId());
        assertEquals(1, orders.count());
        assertEquals(2, inventory.get(id).available());
        assertEquals(1, outbox.count());
        assertThrows(StockConflictException.class, () -> checkout.placeOrder(cart(line(id, 1)), "client-123"));
        long itemId = items.findAll().getFirst().getId();
        checkout.cancelItem(itemId);
        checkout.cancelItem(itemId);
        assertEquals(4, inventory.get(id).available());
        assertEquals(2, outbox.count());
        var event = outbox.findAll().getFirst().event();
        projection.accept(event);
        projection.accept(event);
        assertEquals(1, projected.count());
    }

    @Test
    void anotherCustomerCannotCancel() {
        long id = product(2);
        checkout.placeOrder(cart(line(id, 1)));
        var other = users.saveAndFlush(User.builder().name("Other").email("other@example.test")
                .phoneNumber("0000000001").password("test-only").role(UserRole.USER).build());
        when(userService.getLoginUser()).thenReturn(other);
        assertThrows(com.ecommerce.sportshub.exception.NotFoundException.class,
                () -> checkout.cancelItem(items.findAll().getFirst().getId()));
        assertEquals(1, inventory.get(id).available());
    }

    @Test
    void retryIgnoresLineOrderAndSplitQuantities() {
        long ball = product(3);
        long racket = product(1);
        var first = checkout.placeOrder(cart(line(ball, 1), line(racket, 1), line(ball, 2)), "retry");
        var retry = checkout.placeOrder(cart(line(racket, 1), line(ball, 3)), "retry");

        assertEquals(first.getOrderId(), retry.getOrderId());
        assertEquals(0, inventory.get(ball).available());
        assertEquals(0, inventory.get(racket).available());
        assertEquals(1, orders.count());
        assertEquals(3, items.count());
        assertEquals(1, outbox.count());
    }

    @Test
    void sameKeyIsIndependentForDifferentCustomers() {
        long id = product(3);
        var first = checkout.placeOrder(cart(line(id, 1)), "shared-key");
        var secondBuyer = users.saveAndFlush(User.builder().name("Second buyer")
                .email("second@example.test").phoneNumber("0000000002")
                .password("test-only").role(UserRole.USER).build());
        when(userService.getLoginUser()).thenReturn(secondBuyer);
        var second = checkout.placeOrder(cart(line(id, 2)), "shared-key");

        assertNotEquals(first.getOrderId(), second.getOrderId());
        assertEquals(second.getOrderId(), checkout.placeOrder(cart(line(id, 2)), "shared-key").getOrderId());
        assertEquals(0, inventory.get(id).available());
        assertEquals(2, orders.count());
        assertEquals(2, items.count());
        assertEquals(2, outbox.count());
    }

    @Test
    void competingCartsInReverseOrderCommitOnlyOneCompleteReservation() throws Exception {
        long ball = product(2);
        long racket = product(1);
        var firstBuyer = userService.getLoginUser();
        var secondBuyer = users.saveAndFlush(User.builder().name("Second buyer")
                .email("second@example.test").phoneNumber("0000000002")
                .password("test-only").role(UserRole.USER).build());
        var current = new ThreadLocal<User>();
        when(userService.getLoginUser()).thenAnswer(invocation -> current.get());
        var start = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> {
                current.set(firstBuyer);
                start.await(10, TimeUnit.SECONDS);
                return tryCheckout(cart(line(ball, 1), line(racket, 1)));
            });
            var second = pool.submit(() -> {
                current.set(secondBuyer);
                start.await(10, TimeUnit.SECONDS);
                return tryCheckout(cart(line(racket, 1), line(ball, 1)));
            });

            assertNotEquals(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
            assertEquals(1, inventory.get(ball).available());
            assertEquals(0, inventory.get(racket).available());
            assertEquals(1, orders.count());
            assertEquals(2, items.count());
            assertEquals(1, outbox.count());
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
        }
    }

    private boolean tryCheckout(OrderRequest request) {
        try {
            checkout.placeOrder(request);
            return true;
        } catch (StockConflictException expected) {
            return false;
        }
    }

    @Test
    void concurrentIdempotencyKeysProduceOneOrder() throws Exception {
        long id = product(8);
        var pool = Executors.newFixedThreadPool(4);
        try {
            var tasks = new ArrayList<Callable<Long>>();
            for (int i = 0; i < 8; i++)
                tasks.add(() -> checkout.placeOrder(cart(line(id, 1)), "same-key").getOrderId());
            var results = pool.invokeAll(tasks, 30, TimeUnit.SECONDS);
            var first = results.getFirst().get();
            for (var result : results) assertEquals(first, result.get());
            assertEquals(1, orders.count());
            assertEquals(7, inventory.get(id).available());
        } finally {
            pool.shutdownNow();
        }
    }
}
