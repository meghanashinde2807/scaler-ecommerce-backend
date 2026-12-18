
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.OrderRequest;
import com.scaler.ecommerce.dto.OrderResponse;
import com.scaler.ecommerce.entity.OrderStatus;
import com.scaler.ecommerce.service.OrderService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    @Mock
    private OrderService orderService;

    @Mock
    private OrderRequest orderRequest;

    @Mock
    private OrderResponse orderResponse;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private OrderController orderController;

    @Test
    void createOrderSuccessfully() {

        when(orderService.createOrder(orderRequest, authentication))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.createOrder(orderRequest, authentication);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(orderService).createOrder(orderRequest, authentication);
    }

    @Test
    void createOrderPropagatesServiceException() {

        when(orderService.createOrder(orderRequest, authentication))
                .thenThrow(new RuntimeException("Order creation failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderController.createOrder(
                        orderRequest,
                        authentication
                )
        );

        assertEquals("Order creation failed", exception.getMessage());

        verify(orderService).createOrder(orderRequest, authentication);
    }

    @Test
    void getMyOrdersSuccessfully() {

        List<OrderResponse> orders = List.of(orderResponse);

        when(orderService.getMyOrders(authentication))
                .thenReturn(orders);

        ResponseEntity<List<OrderResponse>> response =
                orderController.getMyOrders(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orders, response.getBody());
        assertEquals(1, response.getBody().size());

        verify(orderService).getMyOrders(authentication);
    }

    @Test
    void getMyOrdersReturnsEmptyListSuccessfully() {

        when(orderService.getMyOrders(authentication))
                .thenReturn(List.of());

        ResponseEntity<List<OrderResponse>> response =
                orderController.getMyOrders(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(orderService).getMyOrders(authentication);
    }

    @Test
    void getMyOrdersPropagatesServiceException() {

        when(orderService.getMyOrders(authentication))
                .thenThrow(new RuntimeException("Unable to retrieve orders"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderController.getMyOrders(authentication)
        );

        assertEquals("Unable to retrieve orders", exception.getMessage());

        verify(orderService).getMyOrders(authentication);
    }

    @Test
    void getOrderByIdSuccessfully() {

        Long orderId = 1L;

        when(orderService.getOrderById(orderId, authentication))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.getOrderById(orderId, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(orderService).getOrderById(orderId, authentication);
    }

    @Test
    void getOrderByIdPropagatesServiceException() {

        Long orderId = 999L;

        when(orderService.getOrderById(orderId, authentication))
                .thenThrow(new RuntimeException("Order not found"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderController.getOrderById(
                        orderId,
                        authentication
                )
        );

        assertEquals("Order not found", exception.getMessage());

        verify(orderService).getOrderById(orderId, authentication);
    }

    @Test
    void getAllOrdersSuccessfully() {

        List<OrderResponse> orders = List.of(orderResponse);

        when(orderService.getAllOrders()).thenReturn(orders);

        ResponseEntity<List<OrderResponse>> response =
                orderController.getAllOrders();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orders, response.getBody());
        assertEquals(1, response.getBody().size());

        verify(orderService).getAllOrders();
    }

    @Test
    void getAllOrdersReturnsEmptyListSuccessfully() {

        when(orderService.getAllOrders()).thenReturn(List.of());

        ResponseEntity<List<OrderResponse>> response =
                orderController.getAllOrders();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(orderService).getAllOrders();
    }

    @Test
    void getAllOrdersPropagatesServiceException() {

        when(orderService.getAllOrders())
                .thenThrow(new RuntimeException("Unable to retrieve all orders"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderController.getAllOrders()
        );

        assertEquals(
                "Unable to retrieve all orders",
                exception.getMessage()
        );

        verify(orderService).getAllOrders();
    }

    @Test
    void updateOrderStatusSuccessfully() {

        Long orderId = 1L;
        OrderStatus status = OrderStatus.CONFIRMED;

        when(orderService.updateOrderStatus(orderId, status))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.updateOrderStatus(orderId, status);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(orderService).updateOrderStatus(orderId, status);
    }

    @Test
    void updateOrderStatusPropagatesServiceException() {

        Long orderId = 999L;
        OrderStatus status = OrderStatus.CONFIRMED;

        when(orderService.updateOrderStatus(orderId, status))
                .thenThrow(new RuntimeException("Unable to update order status"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderController.updateOrderStatus(orderId, status)
        );

        assertEquals(
                "Unable to update order status",
                exception.getMessage()
        );

        verify(orderService).updateOrderStatus(orderId, status);
    }
}
