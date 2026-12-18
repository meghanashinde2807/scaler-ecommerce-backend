
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.PaymentRequest;
import com.scaler.ecommerce.dto.PaymentResponse;
import com.scaler.ecommerce.dto.RefundRequest;
import com.scaler.ecommerce.dto.RefundResponse;
import com.scaler.ecommerce.dto.StripeCheckoutResponse;

import com.scaler.ecommerce.entity.Order;
import com.scaler.ecommerce.entity.OrderStatus;
import com.scaler.ecommerce.entity.Payment;
import com.scaler.ecommerce.entity.PaymentStatus;
import com.scaler.ecommerce.entity.Refund;
import com.scaler.ecommerce.entity.RefundStatus;
import com.scaler.ecommerce.entity.StripeWebhookEvent;
import com.scaler.ecommerce.entity.User;

import com.scaler.ecommerce.repository.OrderRepository;
import com.scaler.ecommerce.repository.PaymentRepository;
import com.scaler.ecommerce.repository.RefundRepository;
import com.scaler.ecommerce.repository.StripeWebhookEventRepository;
import com.scaler.ecommerce.repository.UserRepository;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StripeWebhookEventRepository stripeWebhookEventRepository;

    @Mock
    private RefundRepository refundRepository;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private StripeClient stripeClient;

    @Mock
    private EcommerceMetricsService ecommerceMetricsService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private PaymentService paymentService;

    private User user;
    private User anotherUser;
    private Order order;
    private Payment payment;

    @BeforeEach
    void setUp() {

        user = new User();
        user.setId(1L);
        user.setEmail("customer@test.com");

        anotherUser = new User();
        anotherUser.setId(2L);
        anotherUser.setEmail("another@test.com");

        order = new Order();
        order.setId(10L);
        order.setUser(user);
        order.setTotalAmount(new BigDecimal("1000.00"));
        order.setStatus(OrderStatus.PENDING);

        payment = new Payment();
        payment.setId(100L);
        payment.setOrder(order);
        payment.setAmount(new BigDecimal("1000.00"));
        payment.setPaymentMethod("CARD");
        payment.setStatus(PaymentStatus.PENDING);
        payment.setPaymentDate(LocalDateTime.now());

        lenient().when(authentication.getName())
                .thenReturn("customer@test.com");

        ReflectionTestUtils.setField(paymentService, "stripeCurrency", "inr");

        ReflectionTestUtils.setField(
                paymentService,
                "successUrl",
                "http://localhost:3000/success"
        );

        ReflectionTestUtils.setField(
                paymentService,
                "cancelUrl",
                "http://localhost:3000/cancel"
        );
    }

    // ----------------------------------------------------
    // CREATE PAYMENT TESTS
    // ----------------------------------------------------

    @Test
    void createPaymentSuccessfully() {

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> {
                    Payment saved = invocation.getArgument(0);
                    saved.setId(100L);
                    return saved;
                });

        PaymentResponse response = paymentService.createPayment(
                new PaymentRequest(10L, " CARD "),
                authentication
        );

        assertNotNull(response);
        assertEquals(100L, response.paymentId());
        assertEquals(10L, response.orderId());
        assertEquals(new BigDecimal("1000.00"), response.amount());
        assertEquals("CARD", response.paymentMethod());
        assertEquals(PaymentStatus.PENDING, response.status());

        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void createPaymentFailsWhenUserDoesNotExist() {

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createPayment(
                        new PaymentRequest(10L, "CARD"),
                        authentication
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void createPaymentFailsWhenOrderDoesNotExist() {

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createPayment(
                        new PaymentRequest(10L, "CARD"),
                        authentication
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void createPaymentFailsWhenOrderBelongsToAnotherUser() {

        order.setUser(anotherUser);

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(order));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createPayment(
                        new PaymentRequest(10L, "CARD"),
                        authentication
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(paymentRepository, never()).save(any());
    }

    // ----------------------------------------------------
    // STRIPE CHECKOUT TESTS
    // ----------------------------------------------------

    @Test
    void createStripeCheckoutSuccessfully() throws Exception {

        Session session = mock(Session.class);

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByIdempotencyKey("checkout-key-001"))
                .thenReturn(Optional.empty());

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> {
                    Payment saved = invocation.getArgument(0);
                    saved.setId(100L);
                    return saved;
                });

        when(stripeClient.v1().checkout().sessions()
                .create(
                        any(SessionCreateParams.class),
                        any(RequestOptions.class)
                ))
                .thenReturn(session);

        when(session.getId()).thenReturn("cs_test_123");
        when(session.getUrl())
                .thenReturn("https://checkout.stripe.com/test");

        StripeCheckoutResponse response =
                paymentService.createStripeCheckout(
                        new PaymentRequest(10L, "STRIPE"),
                        authentication,
                        "checkout-key-001"
                );

        assertNotNull(response);
        assertEquals(100L, response.getPaymentId());
        assertEquals("cs_test_123", response.getSessionId());
        assertEquals(
                "https://checkout.stripe.com/test",
                response.getCheckoutUrl()
        );

        verify(paymentRepository, times(2)).save(any(Payment.class));
    }

    @Test
    void createStripeCheckoutFailsWhenIdempotencyKeyIsMissing() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createStripeCheckout(
                        new PaymentRequest(10L, "STRIPE"),
                        authentication,
                        " "
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createStripeCheckoutFailsWhenOrderBelongsToAnotherUser() {

        order.setUser(anotherUser);

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(order));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createStripeCheckout(
                        new PaymentRequest(10L, "STRIPE"),
                        authentication,
                        "checkout-key-002"
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void createStripeCheckoutFailsWhenIdempotencyKeyBelongsToAnotherOrder() {

        Payment existingPayment = new Payment();
        existingPayment.setId(200L);

        Order anotherOrder = new Order();
        anotherOrder.setId(99L);

        existingPayment.setOrder(anotherOrder);
        existingPayment.setIdempotencyKey("checkout-key-003");

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByIdempotencyKey("checkout-key-003"))
                .thenReturn(Optional.of(existingPayment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createStripeCheckout(
                        new PaymentRequest(10L, "STRIPE"),
                        authentication,
                        "checkout-key-003"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void createStripeCheckoutFailsWhenOrderIsCancelled() {

        order.setStatus(OrderStatus.CANCELLED);

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByIdempotencyKey("cancelled-checkout-key"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createStripeCheckout(
                        new PaymentRequest(10L, "STRIPE"),
                        authentication,
                        "cancelled-checkout-key"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void createStripeCheckoutReturnsExistingSessionWhenOrderIsConfirmed()
            throws Exception {

        order.setStatus(OrderStatus.CONFIRMED);

        Payment existingPayment = new Payment();
        existingPayment.setId(200L);
        existingPayment.setOrder(order);
        existingPayment.setAmount(new BigDecimal("1000.00"));
        existingPayment.setPaymentMethod("STRIPE");
        existingPayment.setStatus(PaymentStatus.SUCCESS);
        existingPayment.setIdempotencyKey("existing-checkout-key");
        existingPayment.setStripeSessionId("cs_existing_123");

        Session existingSession = mock(Session.class);

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByIdempotencyKey("existing-checkout-key"))
                .thenReturn(Optional.of(existingPayment));

        // PaymentService calls the one-argument retrieve() method.
        when(stripeClient.v1().checkout().sessions()
                .retrieve("cs_existing_123"))
                .thenReturn(existingSession);

        when(existingSession.getId()).thenReturn("cs_existing_123");
        when(existingSession.getUrl())
                .thenReturn("https://checkout.stripe.com/existing");

        StripeCheckoutResponse response =
                paymentService.createStripeCheckout(
                        new PaymentRequest(10L, "STRIPE"),
                        authentication,
                        "existing-checkout-key"
                );

        assertNotNull(response);
        assertEquals(200L, response.getPaymentId());
        assertEquals("cs_existing_123", response.getSessionId());
        assertEquals(
                "https://checkout.stripe.com/existing",
                response.getCheckoutUrl()
        );

        verify(stripeClient.v1().checkout().sessions())
                .retrieve("cs_existing_123");

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    // ----------------------------------------------------
    // PAYMENT RETRIEVAL TESTS
    // ----------------------------------------------------

    @Test
    void getMyPaymentsSuccessfully() {

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(paymentRepository.findByOrder_User(user))
                .thenReturn(List.of(payment));

        List<PaymentResponse> responses =
                paymentService.getMyPayments(authentication);

        assertEquals(1, responses.size());
        assertEquals(100L, responses.get(0).paymentId());
        assertEquals(10L, responses.get(0).orderId());
    }

    @Test
    void getAllPaymentsSuccessfully() {

        when(paymentRepository.findAll())
                .thenReturn(List.of(payment));

        List<PaymentResponse> responses =
                paymentService.getAllPayments();

        assertEquals(1, responses.size());
        assertEquals(100L, responses.get(0).paymentId());
    }

    // ----------------------------------------------------
    // PAYMENT STATUS TESTS
    // ----------------------------------------------------

    @Test
    void updatePaymentStatusSuccessfully() {

        when(paymentRepository.findById(100L))
                .thenReturn(Optional.of(payment));

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResponse response =
                paymentService.updatePaymentStatus(
                        100L,
                        PaymentStatus.SUCCESS
                );

        assertEquals(PaymentStatus.SUCCESS, response.status());

        verify(ecommerceMetricsService)
                .incrementSuccessfulPayments();
    }

    @Test
    void updateStripePaymentStatusManuallyFails() {

        payment.setPaymentMethod("STRIPE");

        when(paymentRepository.findById(100L))
                .thenReturn(Optional.of(payment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.updatePaymentStatus(
                        100L,
                        PaymentStatus.SUCCESS
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(paymentRepository, never()).save(any());
    }

    // ----------------------------------------------------
    // REFUND VALIDATION AND IDEMPOTENCY TESTS
    // ----------------------------------------------------

    @Test
    void createRefundFailsWhenIdempotencyKeyIsMissing() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, new BigDecimal("100.00")),
                        " "
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createRefundFailsWhenAmountIsInvalid() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, BigDecimal.ZERO),
                        "refund-key-001"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createRefundReturnsExistingRefundForSameIdempotencyKey() {

        Refund existingRefund = new Refund();
        existingRefund.setId(50L);
        existingRefund.setPayment(payment);
        existingRefund.setAmount(new BigDecimal("100.00"));
        existingRefund.setStripeRefundId("re_existing_001");
        existingRefund.setStatus(RefundStatus.SUCCEEDED);
        existingRefund.setCreatedAt(LocalDateTime.now());

        when(refundRepository.findByIdempotencyKey("refund-key-002"))
                .thenReturn(Optional.of(existingRefund));

        RefundResponse response = paymentService.createRefund(
                new RefundRequest(100L, new BigDecimal("100.00")),
                "refund-key-002"
        );

        assertEquals(50L, response.refundId());
        assertEquals(100L, response.paymentId());
        assertEquals(RefundStatus.SUCCEEDED, response.status());

        verify(paymentRepository, never()).findByIdForUpdate(anyLong());
    }

    @Test
    void createRefundFailsWhenIdempotencyKeyIsReusedWithDifferentAmount() {

        Refund existingRefund = new Refund();
        existingRefund.setId(50L);
        existingRefund.setPayment(payment);
        existingRefund.setAmount(new BigDecimal("100.00"));
        existingRefund.setStatus(RefundStatus.SUCCEEDED);

        when(refundRepository.findByIdempotencyKey("refund-key-003"))
                .thenReturn(Optional.of(existingRefund));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, new BigDecimal("200.00")),
                        "refund-key-003"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    // ----------------------------------------------------
    // REFUND VALIDATION TESTS
    // ----------------------------------------------------

    @Test
    void createRefundFailsWhenPaymentDoesNotExist() {

        when(refundRepository.findByIdempotencyKey("refund-missing-payment"))
                .thenReturn(Optional.empty());

        when(paymentRepository.findByIdForUpdate(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(999L, new BigDecimal("100.00")),
                        "refund-missing-payment"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void createRefundFailsWhenPaymentMethodIsNotStripe() {

        payment.setPaymentMethod("CARD");
        payment.setStatus(PaymentStatus.SUCCESS);

        when(refundRepository.findByIdempotencyKey("refund-card"))
                .thenReturn(Optional.empty());

        when(paymentRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, new BigDecimal("100.00")),
                        "refund-card"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createRefundFailsWhenPaymentIsNotSuccessful() {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.PENDING);

        when(refundRepository.findByIdempotencyKey("refund-pending"))
                .thenReturn(Optional.empty());

        when(paymentRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, new BigDecimal("100.00")),
                        "refund-pending"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createRefundFailsWhenStripePaymentIntentIsMissing() {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setStripePaymentIntentId(null);

        when(refundRepository.findByIdempotencyKey("refund-no-intent"))
                .thenReturn(Optional.empty());

        when(paymentRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, new BigDecimal("100.00")),
                        "refund-no-intent"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createRefundFailsWhenAmountExceedsRemainingBalance() {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setStripePaymentIntentId("pi_test_123");

        when(refundRepository.findByIdempotencyKey("refund-exceeds"))
                .thenReturn(Optional.empty());

        when(paymentRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        when(refundRepository.getTotalRefundedOrPendingAmount(100L))
                .thenReturn(new BigDecimal("900.00"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, new BigDecimal("200.00")),
                        "refund-exceeds"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createRefundFailsWhenAmountHasMoreThanTwoDecimalPlaces() {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setStripePaymentIntentId("pi_test_123");

        when(refundRepository.findByIdempotencyKey("refund-decimals"))
                .thenReturn(Optional.empty());

        when(paymentRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, new BigDecimal("100.001")),
                        "refund-decimals"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    // ----------------------------------------------------
    // REFUND SUCCESS AND STRIPE FAILURE TESTS
    // ----------------------------------------------------

    @Test
    void createRefundSuccessfully() throws Exception {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setStripePaymentIntentId("pi_test_123");

        com.stripe.model.Refund stripeResponse =
                mock(com.stripe.model.Refund.class);

        when(paymentRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        when(refundRepository.findByIdempotencyKey("refund-success-001"))
                .thenReturn(Optional.empty());

        when(refundRepository.getTotalRefundedOrPendingAmount(100L))
                .thenReturn(BigDecimal.ZERO);

        when(refundRepository.save(any(Refund.class)))
                .thenAnswer(invocation -> {
                    Refund saved = invocation.getArgument(0);
                    saved.setId(50L);
                    return saved;
                });

        when(stripeClient.v1().refunds()
                .create(
                        any(RefundCreateParams.class),
                        any(RequestOptions.class)
                ))
                .thenReturn(stripeResponse);

        when(stripeResponse.getId()).thenReturn("re_test_success_123");
        when(stripeResponse.getStatus()).thenReturn("succeeded");

        when(refundRepository.findByPayment_IdAndStatus(
                100L,
                RefundStatus.SUCCEEDED
        )).thenReturn(List.of(createSuccessfulRefund(50L, payment)));

        RefundResponse response = paymentService.createRefund(
                new RefundRequest(100L, new BigDecimal("100.00")),
                "refund-success-001"
        );

        assertNotNull(response);
        assertEquals(50L, response.refundId());
        assertEquals(100L, response.paymentId());
        assertEquals(new BigDecimal("100.00"), response.refundAmount());
        assertEquals("re_test_success_123", response.stripeRefundId());
        assertEquals(RefundStatus.SUCCEEDED, response.status());

        verify(ecommerceMetricsService)
                .incrementRefundsProcessed();
    }

    @Test
    void createRefundFailsWhenStripeRefundCreationThrowsException() throws Exception {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setStripePaymentIntentId("pi_test_123");

        StripeException stripeException = mock(StripeException.class);

        when(paymentRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        when(refundRepository.findByIdempotencyKey("refund-stripe-failure"))
                .thenReturn(Optional.empty());

        when(refundRepository.getTotalRefundedOrPendingAmount(100L))
                .thenReturn(BigDecimal.ZERO);

        when(refundRepository.save(any(Refund.class)))
                .thenAnswer(invocation -> {
                    Refund saved = invocation.getArgument(0);
                    saved.setId(51L);
                    return saved;
                });

        when(stripeClient.v1().refunds()
                .create(
                        any(RefundCreateParams.class),
                        any(RequestOptions.class)
                ))
                .thenThrow(stripeException);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.createRefund(
                        new RefundRequest(100L, new BigDecimal("100.00")),
                        "refund-stripe-failure"
                )
        );

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    }

    // ----------------------------------------------------
    // STRIPE WEBHOOK TESTS
    // ----------------------------------------------------

    @Test
    void processStripeWebhookEventHandlesExpiredCheckout() {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.PENDING);
        payment.setStripeSessionId("cs_expired_123");

        Session session = mock(Session.class);
        Event event = mock(Event.class);
        EventDataObjectDeserializer deserializer =
                mock(EventDataObjectDeserializer.class);

        when(event.getId()).thenReturn("evt_checkout_expired");
        when(event.getType()).thenReturn("checkout.session.expired");
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);

        when(deserializer.getObject())
                .thenReturn(Optional.<StripeObject>of(session));

        when(session.getId()).thenReturn("cs_expired_123");

        when(stripeWebhookEventRepository.existsByEventId(
                "evt_checkout_expired"
        )).thenReturn(false);

        when(paymentRepository.findByStripeSessionId("cs_expired_123"))
                .thenReturn(Optional.of(payment));

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        paymentService.processStripeWebhookEvent(event);

        assertEquals(PaymentStatus.FAILED, payment.getStatus());

        verify(paymentRepository).save(payment);

        verify(ecommerceMetricsService)
                .incrementFailedPayments();

        verify(stripeWebhookEventRepository)
                .save(any(StripeWebhookEvent.class));
    }

    @Test
    void processStripeWebhookEventHandlesSuccessfulPaymentIntent() {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.PENDING);

        Event event = mock(Event.class);
        EventDataObjectDeserializer deserializer =
                mock(EventDataObjectDeserializer.class);

        PaymentIntent paymentIntent = mock(PaymentIntent.class);

        when(event.getId()).thenReturn("evt_payment_intent_success");
        when(event.getType()).thenReturn("payment_intent.succeeded");
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);

        when(deserializer.getObject())
                .thenReturn(Optional.<StripeObject>of(paymentIntent));

        when(paymentIntent.getId()).thenReturn("pi_success_001");
        when(paymentIntent.getMetadata())
                .thenReturn(Map.of("paymentId", "100"));

        when(stripeWebhookEventRepository.existsByEventId(
                "evt_payment_intent_success"
        )).thenReturn(false);

        when(paymentRepository.findById(100L))
                .thenReturn(Optional.of(payment));

        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        paymentService.processStripeWebhookEvent(event);

        assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
        assertEquals("pi_success_001", payment.getStripePaymentIntentId());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());

        verify(paymentRepository).save(payment);
        verify(orderRepository).save(order);

        verify(ecommerceMetricsService)
                .incrementSuccessfulPayments();

        verify(stripeWebhookEventRepository)
                .save(any(StripeWebhookEvent.class));
    }

    @Test
    void processStripeWebhookEventHandlesFailedPaymentIntent() {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.PENDING);

        Event event = mock(Event.class);
        EventDataObjectDeserializer deserializer =
                mock(EventDataObjectDeserializer.class);

        PaymentIntent paymentIntent = mock(PaymentIntent.class);

        when(event.getId()).thenReturn("evt_payment_intent_failed");
        when(event.getType()).thenReturn("payment_intent.payment_failed");
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);

        when(deserializer.getObject())
                .thenReturn(Optional.<StripeObject>of(paymentIntent));

        when(paymentIntent.getId()).thenReturn("pi_failed_001");
        when(paymentIntent.getMetadata())
                .thenReturn(Map.of("paymentId", "100"));

        when(stripeWebhookEventRepository.existsByEventId(
                "evt_payment_intent_failed"
        )).thenReturn(false);

        when(paymentRepository.findById(100L))
                .thenReturn(Optional.of(payment));

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        paymentService.processStripeWebhookEvent(event);

        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        assertEquals("pi_failed_001", payment.getStripePaymentIntentId());

        verify(paymentRepository).save(payment);

        verify(ecommerceMetricsService)
                .incrementFailedPayments();

        verify(stripeWebhookEventRepository)
                .save(any(StripeWebhookEvent.class));
    }

    @Test
    void processStripeWebhookEventHandlesSuccessfulRefund() {

        payment.setPaymentMethod("STRIPE");
        payment.setStatus(PaymentStatus.SUCCESS);

        Refund localRefund = new Refund();
        localRefund.setId(50L);
        localRefund.setPayment(payment);
        localRefund.setAmount(new BigDecimal("100.00"));
        localRefund.setStripeRefundId("re_webhook_001");
        localRefund.setStatus(RefundStatus.PENDING);

        Event event = mock(Event.class);
        EventDataObjectDeserializer deserializer =
                mock(EventDataObjectDeserializer.class);

        com.stripe.model.Refund stripeRefund =
                mock(com.stripe.model.Refund.class);

        when(event.getId()).thenReturn("evt_refund_success");
        when(event.getType()).thenReturn("refund.updated");
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);

        when(deserializer.getObject())
                .thenReturn(Optional.<StripeObject>of(stripeRefund));

        when(stripeRefund.getId()).thenReturn("re_webhook_001");
        when(stripeRefund.getStatus()).thenReturn("succeeded");

        when(stripeWebhookEventRepository.existsByEventId(
                "evt_refund_success"
        )).thenReturn(false);

        when(refundRepository.findByStripeRefundId("re_webhook_001"))
                .thenReturn(Optional.of(localRefund));

        when(refundRepository.findByPayment_IdAndStatus(
                100L,
                RefundStatus.SUCCEEDED
        )).thenReturn(List.of(localRefund));

        when(refundRepository.save(any(Refund.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        paymentService.processStripeWebhookEvent(event);

        assertEquals(RefundStatus.SUCCEEDED, localRefund.getStatus());

        verify(refundRepository).save(localRefund);

        verify(ecommerceMetricsService)
                .incrementRefundsProcessed();

        verify(paymentRepository, never())
                .save(any(Payment.class));

        verify(stripeWebhookEventRepository)
                .save(any(StripeWebhookEvent.class));
    }

    // ----------------------------------------------------
    // TEST HELPER
    // ----------------------------------------------------

    private Refund createSuccessfulRefund(
            Long refundId,
            Payment payment) {

        Refund refund = new Refund();
        refund.setId(refundId);
        refund.setPayment(payment);
        refund.setAmount(new BigDecimal("100.00"));
        refund.setStripeRefundId("re_test_success_123");
        refund.setStatus(RefundStatus.SUCCEEDED);
        refund.setCreatedAt(LocalDateTime.now());

        return refund;
    }
}
