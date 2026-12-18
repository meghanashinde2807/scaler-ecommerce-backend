
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.OrderItemRequest;
import com.scaler.ecommerce.dto.OrderItemResponse;
import com.scaler.ecommerce.dto.OrderRequest;
import com.scaler.ecommerce.dto.OrderResponse;
import com.scaler.ecommerce.entity.*;
import com.scaler.ecommerce.repository.OrderRepository;
import com.scaler.ecommerce.repository.PaymentRepository;
import com.scaler.ecommerce.repository.ProductRepository;
import com.scaler.ecommerce.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final EcommerceMetricsService ecommerceMetricsService;

    public OrderService(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            PaymentRepository paymentRepository,
            EcommerceMetricsService ecommerceMetricsService) {

        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.paymentRepository = paymentRepository;
        this.ecommerceMetricsService = ecommerceMetricsService;
    }

    // Place a new order
    @Transactional
    public OrderResponse createOrder(
            OrderRequest request,
            Authentication authentication) {

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderItemRequest itemRequest : request.items()) {

            Product product = productRepository
                    .findByIdForUpdate(itemRequest.productId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Product not found"));

            if (product.getStockQuantity() < itemRequest.quantity()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Insufficient stock for product: " + product.getName());
            }

            BigDecimal price = product.getPrice();

            BigDecimal subtotal = price.multiply(
                    BigDecimal.valueOf(itemRequest.quantity()));

            totalAmount = totalAmount.add(subtotal);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(itemRequest.quantity());
            orderItem.setPrice(price);

            order.getItems().add(orderItem);

            product.setStockQuantity(
                    product.getStockQuantity() - itemRequest.quantity());

            productRepository.save(product);
        }

        order.setTotalAmount(totalAmount);

        Order savedOrder = orderRepository.save(order);

        // Increment metric only after successful transaction commit
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        ecommerceMetricsService.incrementOrdersCreated();
                    }
                }
        );

        return convertToResponse(savedOrder);
    }

    // Get logged-in customer's orders
    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders(Authentication authentication) {

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        return orderRepository.findByUser(user)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get order by ID - owner or ADMIN
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(
            Long orderId,
            Authentication authentication) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        if (!isAdmin &&
                !order.getUser().getEmail().equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You cannot access this order");
        }

        return convertToResponse(order);
    }

    // ADMIN: Get all orders
    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {

        return orderRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // ADMIN: Update order status
    @Transactional
    public OrderResponse updateOrderStatus(
            Long orderId,
            OrderStatus status) {

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (status == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Order status is required");
        }

        if (order.getStatus() == status) {
            return convertToResponse(order);
        }

        validateStatusTransition(order.getStatus(), status);

        if (status == OrderStatus.CANCELLED) {
            validateCancellationPaymentStatus(order);
            restoreInventory(order);
        }

        order.setStatus(status);

        return convertToResponse(orderRepository.save(order));
    }

    // Validate permitted order status transitions
    private void validateStatusTransition(
            OrderStatus currentStatus,
            OrderStatus newStatus) {

        boolean allowed = switch (currentStatus) {
            case PENDING ->
                    newStatus == OrderStatus.CONFIRMED
                            || newStatus == OrderStatus.CANCELLED;

            case CONFIRMED ->
                    newStatus == OrderStatus.SHIPPED
                            || newStatus == OrderStatus.CANCELLED;

            case SHIPPED ->
                    newStatus == OrderStatus.DELIVERED;

            case DELIVERED, CANCELLED -> false;
        };

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid order status transition: "
                            + currentStatus + " -> " + newStatus);
        }
    }

    // Prevent cancellation while payments are pending or not fully refunded
    private void validateCancellationPaymentStatus(Order order) {

        List<Payment> payments =
                paymentRepository.findByOrder_Id(order.getId());

        for (Payment payment : payments) {

            if (payment.getStatus() == PaymentStatus.PENDING) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Order cannot be cancelled while a payment is pending");
            }

            if (payment.getStatus() == PaymentStatus.SUCCESS) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Order cannot be cancelled until its successful payment is fully refunded");
            }
        }
    }

    // Restore stock for every item in a cancelled order
    private void restoreInventory(Order order) {

        for (OrderItem item : order.getItems()) {

            Product product = productRepository
                    .findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found while restoring inventory"));

            product.setStockQuantity(
                    product.getStockQuantity() + item.getQuantity());

            productRepository.save(product);
        }
    }

    // Convert Order entity into response DTO
    private OrderResponse convertToResponse(Order order) {

        List<OrderItemResponse> itemResponses =
                order.getItems().stream()
                        .map(item -> new OrderItemResponse(
                                item.getProduct().getId(),
                                item.getProduct().getName(),
                                item.getQuantity(),
                                item.getPrice(),
                                item.getPrice().multiply(
                                        BigDecimal.valueOf(item.getQuantity()))
                        ))
                        .toList();

        return new OrderResponse(
                order.getId(),
                order.getUser().getId(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                itemResponses
        );
    }
}
