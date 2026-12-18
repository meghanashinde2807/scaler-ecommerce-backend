
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.OrderItemRequest;
import com.scaler.ecommerce.dto.OrderRequest;
import com.scaler.ecommerce.dto.OrderResponse;
import com.scaler.ecommerce.entity.Order;
import com.scaler.ecommerce.entity.OrderStatus;
import com.scaler.ecommerce.entity.Product;
import com.scaler.ecommerce.entity.User;
import com.scaler.ecommerce.repository.OrderRepository;
import com.scaler.ecommerce.repository.ProductRepository;
import com.scaler.ecommerce.repository.UserRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EcommerceMetricsService ecommerceMetricsService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private OrderService orderService;

    @AfterEach
    void cleanUp() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private User createUser(Long id, String email) {
        User user = new User();
        user.setId(id);
        user.setName("Test User");
        user.setEmail(email);
        user.setPassword("password");
        return user;
    }

    private Product createProduct(
            Long id, String name, BigDecimal price, int stock) {

        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(price);
        product.setStockQuantity(stock);
        return product;
    }

    private Order createOrder(User user) {
        Order order = new Order();
        order.setId(100L);
        order.setUser(user);
        order.setTotalAmount(new BigDecimal("100.00"));
        order.setStatus(OrderStatus.PENDING);
        order.setCreatedAt(LocalDateTime.now());
        return order;
    }

    @Test
    void createOrderSuccessfully() {

        User user = createUser(1L, "customer@test.com");

        Product product = createProduct(
                10L, "Laptop", new BigDecimal("50.00"), 10
        );

        when(authentication.getName()).thenReturn("customer@test.com");

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> {
                    Order order = invocation.getArgument(0);
                    order.setId(100L);
                    order.setCreatedAt(LocalDateTime.now());
                    return order;
                });

        TransactionSynchronizationManager.initSynchronization();

        OrderRequest request = new OrderRequest(
                List.of(new OrderItemRequest(10L, 2))
        );

        OrderResponse response =
                orderService.createOrder(request, authentication);

        assertNotNull(response);
        assertEquals(100L, response.orderId());
        assertEquals(new BigDecimal("100.00"), response.totalAmount());
        assertEquals(OrderStatus.PENDING, response.status());

        assertEquals(1, response.items().size());
        assertEquals("Laptop", response.items().get(0).productName());
        assertEquals(2, response.items().get(0).quantity());

        assertEquals(
                new BigDecimal("100.00"),
                response.items().get(0).subtotal()
        );

        assertEquals(8, product.getStockQuantity());

        verify(productRepository).save(product);
        verify(orderRepository).save(any(Order.class));

        List<TransactionSynchronization> synchronizations =
                TransactionSynchronizationManager.getSynchronizations();

        synchronizations.forEach(TransactionSynchronization::afterCommit);

        verify(ecommerceMetricsService).incrementOrdersCreated();
    }

    @Test
    void createOrderFailsWhenUserDoesNotExist() {

        when(authentication.getName()).thenReturn("missing@test.com");

        when(userRepository.findByEmail("missing@test.com"))
                .thenReturn(Optional.empty());

        OrderRequest request = new OrderRequest(
                List.of(new OrderItemRequest(10L, 1))
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(request, authentication)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void createOrderFailsWhenProductDoesNotExist() {

        User user = createUser(1L, "customer@test.com");

        when(authentication.getName()).thenReturn("customer@test.com");

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(productRepository.findById(10L))
                .thenReturn(Optional.empty());

        OrderRequest request = new OrderRequest(
                List.of(new OrderItemRequest(10L, 1))
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(request, authentication)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void createOrderFailsWhenStockIsInsufficient() {

        User user = createUser(1L, "customer@test.com");

        Product product = createProduct(
                10L, "Laptop", new BigDecimal("50.00"), 1
        );

        when(authentication.getName()).thenReturn("customer@test.com");

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        OrderRequest request = new OrderRequest(
                List.of(new OrderItemRequest(10L, 2))
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(request, authentication)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        assertEquals(1, product.getStockQuantity());

        verify(productRepository, never()).save(any(Product.class));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void getMyOrdersSuccessfully() {

        User user = createUser(1L, "customer@test.com");

        Order order = createOrder(user);

        when(authentication.getName()).thenReturn("customer@test.com");

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findByUser(user))
                .thenReturn(List.of(order));

        List<OrderResponse> responses =
                orderService.getMyOrders(authentication);

        assertEquals(1, responses.size());
        assertEquals(100L, responses.get(0).orderId());

        assertEquals(
                new BigDecimal("100.00"),
                responses.get(0).totalAmount()
        );

        verify(orderRepository).findByUser(user);
    }

    @Test
    void customerCannotAccessAnotherUsersOrder() {

        User owner = createUser(1L, "owner@test.com");

        Order order = createOrder(owner);

        when(orderRepository.findById(100L))
                .thenReturn(Optional.of(order));

        when(authentication.getName()).thenReturn("other@test.com");

        when(authentication.getAuthorities()).thenReturn(List.of());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.getOrderById(100L, authentication)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void adminCanAccessAnotherUsersOrder() {

        User owner = createUser(1L, "owner@test.com");

        Order order = createOrder(owner);

        when(orderRepository.findById(100L))
                .thenReturn(Optional.of(order));

        doReturn(List.of(
                new SimpleGrantedAuthority("ROLE_ADMIN")
        )).when(authentication).getAuthorities();

        OrderResponse response =
                orderService.getOrderById(100L, authentication);

        assertNotNull(response);
        assertEquals(100L, response.orderId());
        assertEquals(1L, response.userId());
    }

    @Test
    void customerCanAccessTheirOwnOrder() {

        User owner = createUser(1L, "owner@test.com");

        Order order = createOrder(owner);

        when(orderRepository.findById(100L))
                .thenReturn(Optional.of(order));

        when(authentication.getName()).thenReturn("owner@test.com");

        when(authentication.getAuthorities()).thenReturn(List.of());

        OrderResponse response =
                orderService.getOrderById(100L, authentication);

        assertNotNull(response);
        assertEquals(100L, response.orderId());
    }

    @Test
    void updateOrderStatusSuccessfully() {

        User user = createUser(1L, "customer@test.com");

        Order order = createOrder(user);

        when(orderRepository.findById(100L))
                .thenReturn(Optional.of(order));

        when(orderRepository.save(order)).thenReturn(order);

        OrderResponse response = orderService.updateOrderStatus(
                100L, OrderStatus.SHIPPED
        );

        assertNotNull(response);
        assertEquals(OrderStatus.SHIPPED, response.status());

        verify(orderRepository).save(order);
    }
}


