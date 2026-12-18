
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.OrderRequest;
import com.scaler.ecommerce.dto.OrderResponse;
import com.scaler.ecommerce.entity.OrderStatus;
import com.scaler.ecommerce.service.OrderService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // CUSTOMER: Place a new order
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody OrderRequest request,
            Authentication authentication) {

        OrderResponse response =
                orderService.createOrder(request, authentication);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // CUSTOMER: Get logged-in customer's orders
    @GetMapping("/my-orders")
    public ResponseEntity<List<OrderResponse>> getMyOrders(
            Authentication authentication) {

        return ResponseEntity.ok(
                orderService.getMyOrders(authentication));
    }

    // CUSTOMER / ADMIN: Get order by ID
    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable Long id,
            Authentication authentication) {

        return ResponseEntity.ok(
                orderService.getOrderById(id, authentication));
    }

    // ADMIN: Get all orders
    @GetMapping
    public ResponseEntity<List<OrderResponse>> getAllOrders() {

        return ResponseEntity.ok(orderService.getAllOrders());
    }

    // ADMIN: Update order status
    @PutMapping("/{id}/status")
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @PathVariable Long id,
            @RequestParam OrderStatus status) {

        return ResponseEntity.ok(
                orderService.updateOrderStatus(id, status));
    }
}
