
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.PaymentRequest;
import com.scaler.ecommerce.dto.PaymentResponse;
import com.scaler.ecommerce.dto.StripeCheckoutResponse;
import com.scaler.ecommerce.dto.RefundRequest;
import com.scaler.ecommerce.dto.RefundResponse;

import com.scaler.ecommerce.entity.PaymentStatus;
import com.scaler.ecommerce.service.PaymentService;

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
class PaymentControllerTest {

    @Mock
    private PaymentService paymentService;

    @Mock
    private PaymentRequest paymentRequest;

    @Mock
    private RefundRequest refundRequest;

    @Mock
    private PaymentResponse paymentResponse;

    @Mock
    private StripeCheckoutResponse stripeCheckoutResponse;

    @Mock
    private RefundResponse refundResponse;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private PaymentController paymentController;

    @Test
    void createPaymentSuccessfully() {

        when(paymentService.createPayment(paymentRequest, authentication))
                .thenReturn(paymentResponse);

        ResponseEntity<PaymentResponse> response =
                paymentController.createPayment(
                        paymentRequest,
                        authentication
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(paymentResponse, response.getBody());

        verify(paymentService).createPayment(
                paymentRequest,
                authentication
        );
    }

    @Test
    void createPaymentPropagatesServiceException() {

        when(paymentService.createPayment(paymentRequest, authentication))
                .thenThrow(new RuntimeException("Payment creation failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> paymentController.createPayment(
                        paymentRequest,
                        authentication
                )
        );

        assertEquals("Payment creation failed", exception.getMessage());

        verify(paymentService).createPayment(
                paymentRequest,
                authentication
        );
    }

    @Test
    void createStripeCheckoutSuccessfully() {

        String idempotencyKey = "checkout-key-123";

        when(paymentService.createStripeCheckout(
                paymentRequest,
                authentication,
                idempotencyKey
        )).thenReturn(stripeCheckoutResponse);

        ResponseEntity<StripeCheckoutResponse> response =
                paymentController.createStripeCheckout(
                        paymentRequest,
                        idempotencyKey,
                        authentication
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(stripeCheckoutResponse, response.getBody());

        verify(paymentService).createStripeCheckout(
                paymentRequest,
                authentication,
                idempotencyKey
        );
    }

    @Test
    void createStripeCheckoutPropagatesServiceException() {

        String idempotencyKey = "checkout-key-123";

        when(paymentService.createStripeCheckout(
                paymentRequest,
                authentication,
                idempotencyKey
        )).thenThrow(new RuntimeException("Stripe checkout failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> paymentController.createStripeCheckout(
                        paymentRequest,
                        idempotencyKey,
                        authentication
                )
        );

        assertEquals("Stripe checkout failed", exception.getMessage());

        verify(paymentService).createStripeCheckout(
                paymentRequest,
                authentication,
                idempotencyKey
        );
    }

    @Test
    void createRefundSuccessfully() {

        String idempotencyKey = "refund-key-123";

        when(paymentService.createRefund(refundRequest, idempotencyKey))
                .thenReturn(refundResponse);

        ResponseEntity<RefundResponse> response =
                paymentController.createRefund(
                        refundRequest,
                        idempotencyKey
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(refundResponse, response.getBody());

        verify(paymentService).createRefund(
                refundRequest,
                idempotencyKey
        );
    }

    @Test
    void createRefundPropagatesServiceException() {

        String idempotencyKey = "refund-key-123";

        when(paymentService.createRefund(refundRequest, idempotencyKey))
                .thenThrow(new RuntimeException("Refund creation failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> paymentController.createRefund(
                        refundRequest,
                        idempotencyKey
                )
        );

        assertEquals("Refund creation failed", exception.getMessage());

        verify(paymentService).createRefund(
                refundRequest,
                idempotencyKey
        );
    }

    @Test
    void getMyPaymentsSuccessfully() {

        List<PaymentResponse> payments = List.of(paymentResponse);

        when(paymentService.getMyPayments(authentication))
                .thenReturn(payments);

        ResponseEntity<List<PaymentResponse>> response =
                paymentController.getMyPayments(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(payments, response.getBody());
        assertEquals(1, response.getBody().size());

        verify(paymentService).getMyPayments(authentication);
    }

    @Test
    void getMyPaymentsReturnsEmptyListSuccessfully() {

        when(paymentService.getMyPayments(authentication))
                .thenReturn(List.of());

        ResponseEntity<List<PaymentResponse>> response =
                paymentController.getMyPayments(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(paymentService).getMyPayments(authentication);
    }

    @Test
    void getMyPaymentsPropagatesServiceException() {

        when(paymentService.getMyPayments(authentication))
                .thenThrow(new RuntimeException("Unable to retrieve payments"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> paymentController.getMyPayments(authentication)
        );

        assertEquals("Unable to retrieve payments", exception.getMessage());

        verify(paymentService).getMyPayments(authentication);
    }

    @Test
    void getAllPaymentsSuccessfully() {

        List<PaymentResponse> payments = List.of(paymentResponse);

        when(paymentService.getAllPayments()).thenReturn(payments);

        ResponseEntity<List<PaymentResponse>> response =
                paymentController.getAllPayments();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(payments, response.getBody());
        assertEquals(1, response.getBody().size());

        verify(paymentService).getAllPayments();
    }

    @Test
    void getAllPaymentsReturnsEmptyListSuccessfully() {

        when(paymentService.getAllPayments()).thenReturn(List.of());

        ResponseEntity<List<PaymentResponse>> response =
                paymentController.getAllPayments();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(paymentService).getAllPayments();
    }

    @Test
    void getAllPaymentsPropagatesServiceException() {

        when(paymentService.getAllPayments())
                .thenThrow(new RuntimeException("Unable to retrieve all payments"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> paymentController.getAllPayments()
        );

        assertEquals(
                "Unable to retrieve all payments",
                exception.getMessage()
        );

        verify(paymentService).getAllPayments();
    }

    @Test
    void updatePaymentStatusSuccessfully() {

        Long paymentId = 1L;
        PaymentStatus status = PaymentStatus.SUCCESS;

        when(paymentService.updatePaymentStatus(paymentId, status))
                .thenReturn(paymentResponse);

        ResponseEntity<PaymentResponse> response =
                paymentController.updatePaymentStatus(paymentId, status);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(paymentResponse, response.getBody());

        verify(paymentService).updatePaymentStatus(paymentId, status);
    }

    @Test
    void updatePaymentStatusPropagatesServiceException() {

        Long paymentId = 999L;
        PaymentStatus status = PaymentStatus.SUCCESS;

        when(paymentService.updatePaymentStatus(paymentId, status))
                .thenThrow(new RuntimeException("Payment status update failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> paymentController.updatePaymentStatus(paymentId, status)
        );

        assertEquals(
                "Payment status update failed",
                exception.getMessage()
        );

        verify(paymentService).updatePaymentStatus(paymentId, status);
    }
}
