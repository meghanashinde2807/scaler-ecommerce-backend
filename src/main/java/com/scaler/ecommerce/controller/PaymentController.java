
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.PaymentRequest;
import com.scaler.ecommerce.dto.PaymentResponse;
import com.scaler.ecommerce.dto.StripeCheckoutResponse;
import com.scaler.ecommerce.dto.RefundRequest;
import com.scaler.ecommerce.dto.RefundResponse;

import com.scaler.ecommerce.entity.PaymentStatus;
import com.scaler.ecommerce.service.PaymentService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // Existing simulated payment API
    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody PaymentRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                paymentService.createPayment(request, authentication));
    }

    // Stripe Checkout API
    @PostMapping("/checkout")
    public ResponseEntity<StripeCheckoutResponse> createStripeCheckout(
            @Valid @RequestBody PaymentRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            Authentication authentication) {

        return ResponseEntity.ok(
                paymentService.createStripeCheckout(
                        request,
                        authentication,
                        idempotencyKey));
    }

    // Create Stripe refund (ADMIN only)
    @PostMapping("/refunds")
    public ResponseEntity<RefundResponse> createRefund(
            @Valid @RequestBody RefundRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {

        return ResponseEntity.ok(
                paymentService.createRefund(request, idempotencyKey));
    }

    // Customer payment history
    @GetMapping("/my-payments")
    public ResponseEntity<List<PaymentResponse>> getMyPayments(
            Authentication authentication) {

        return ResponseEntity.ok(
                paymentService.getMyPayments(authentication));
    }

    // Admin payment history
    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getAllPayments() {

        return ResponseEntity.ok(paymentService.getAllPayments());
    }

    // Admin payment status update
    @PutMapping("/{paymentId}/status")
    public ResponseEntity<PaymentResponse> updatePaymentStatus(
            @PathVariable Long paymentId,
            @RequestParam PaymentStatus status) {

        return ResponseEntity.ok(
                paymentService.updatePaymentStatus(paymentId, status));
    }
}
