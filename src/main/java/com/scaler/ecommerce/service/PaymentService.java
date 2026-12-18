
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.PaymentRequest;
import com.scaler.ecommerce.dto.PaymentResponse;
import com.scaler.ecommerce.dto.StripeCheckoutResponse;
import com.scaler.ecommerce.dto.RefundRequest;
import com.scaler.ecommerce.dto.RefundResponse;

import com.scaler.ecommerce.entity.Order;
import com.scaler.ecommerce.entity.OrderStatus;
import com.scaler.ecommerce.entity.Payment;
import com.scaler.ecommerce.entity.PaymentStatus;
import com.scaler.ecommerce.entity.StripeWebhookEvent;
import com.scaler.ecommerce.entity.User;
import com.scaler.ecommerce.entity.Refund;
import com.scaler.ecommerce.entity.RefundStatus;

import com.scaler.ecommerce.repository.OrderRepository;
import com.scaler.ecommerce.repository.PaymentRepository;
import com.scaler.ecommerce.repository.StripeWebhookEventRepository;
import com.scaler.ecommerce.repository.UserRepository;
import com.scaler.ecommerce.repository.RefundRepository;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.param.RefundCreateParams;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final StripeWebhookEventRepository stripeWebhookEventRepository;
    private final RefundRepository refundRepository;
    private final StripeClient stripeClient;
    private final EcommerceMetricsService ecommerceMetricsService;

    @Value("${stripe.currency:inr}")
    private String stripeCurrency;

    @Value("${stripe.success.url}")
    private String successUrl;

    @Value("${stripe.cancel.url}")
    private String cancelUrl;

    public PaymentService(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            UserRepository userRepository,
            StripeWebhookEventRepository stripeWebhookEventRepository,
            RefundRepository refundRepository,
            StripeClient stripeClient,
            EcommerceMetricsService ecommerceMetricsService) {

        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.stripeWebhookEventRepository = stripeWebhookEventRepository;
        this.refundRepository = refundRepository;
        this.stripeClient = stripeClient;
        this.ecommerceMetricsService = ecommerceMetricsService;
    }

    // Existing simulated payment method
    @Transactional
    public PaymentResponse createPayment(
            PaymentRequest request,
            Authentication authentication) {

        User user = getUser(authentication);

        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"));

        if (!order.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot pay for another customer's order");
        }

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setPaymentMethod(request.paymentMethod().trim());
        payment.setStatus(PaymentStatus.PENDING);
        payment.setPaymentDate(LocalDateTime.now());

        return convertToResponse(paymentRepository.save(payment));
    }

    // Stripe Checkout
    @Transactional
    public StripeCheckoutResponse createStripeCheckout(
            PaymentRequest request,
            Authentication authentication,
            String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key header is required");
        }

        User user = getUser(authentication);

        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"));

        if (!order.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot pay for another customer's order");
        }

        Payment payment = paymentRepository
                .findByIdempotencyKey(idempotencyKey)
                .orElse(null);

        if (payment != null) {

            if (!payment.getOrder().getId().equals(order.getId())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used for another order");
            }

            // Return an existing session for an idempotent retry.
            // This is allowed even if the order is now confirmed.
            if (payment.getStripeSessionId() != null) {
                try {
                    Session existingSession = stripeClient.v1()
                            .checkout()
                            .sessions()
                            .retrieve(payment.getStripeSessionId());

                    return new StripeCheckoutResponse(
                            payment.getId(),
                            existingSession.getId(),
                            existingSession.getUrl()
                    );

                } catch (StripeException exception) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_GATEWAY,
                            "Unable to retrieve existing Stripe session",
                            exception);
                }
            }
        }

        // Only pending orders can receive a new checkout session.
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Checkout can only be created for pending orders");
        }

        BigDecimal amount = order.getTotalAmount();

        if (amount == null || amount.signum() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Order amount must be greater than zero");
        }

        if (payment == null) {

            payment = new Payment();
            payment.setOrder(order);
            payment.setAmount(amount);
            payment.setPaymentMethod("STRIPE");
            payment.setStatus(PaymentStatus.PENDING);
            payment.setPaymentDate(LocalDateTime.now());
            payment.setIdempotencyKey(idempotencyKey);

            payment = paymentRepository.save(payment);
        }

        try {

            long amountInSmallestUnit =
                    amount.movePointRight(2).longValueExact();

            SessionCreateParams params =
                    SessionCreateParams.builder()
                            .setMode(SessionCreateParams.Mode.PAYMENT)
                            .setSuccessUrl(successUrl)
                            .setCancelUrl(cancelUrl)
                            .setClientReferenceId(payment.getId().toString())

                            .setPaymentIntentData(
                                    SessionCreateParams.PaymentIntentData.builder()
                                            .putMetadata(
                                                    "paymentId",
                                                    payment.getId().toString())
                                            .build()
                            )

                            .addLineItem(
                                    SessionCreateParams.LineItem.builder()
                                            .setQuantity(1L)
                                            .setPriceData(
                                                    SessionCreateParams.LineItem.PriceData.builder()
                                                            .setCurrency(stripeCurrency)
                                                            .setUnitAmount(amountInSmallestUnit)
                                                            .setProductData(
                                                                    SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                                                            .setName("Order #" + order.getId())
                                                                            .build())
                                                            .build())
                                            .build())
                            .build();

            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey(idempotencyKey)
                    .build();

            Session session = stripeClient.v1()
                    .checkout()
                    .sessions()
                    .create(params, options);

            payment.setStripeSessionId(session.getId());
            paymentRepository.save(payment);

            return new StripeCheckoutResponse(
                    payment.getId(),
                    session.getId(),
                    session.getUrl()
            );

        } catch (StripeException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Stripe Checkout session creation failed",
                    exception);

        } catch (ArithmeticException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid order amount",
                    exception);
        }
    }

    // Create Stripe refund
    @Transactional
    public RefundResponse createRefund(
            RefundRequest request,
            String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key header is required");
        }

        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Refund amount must be greater than zero");
        }

        Refund existingRefund = refundRepository
                .findByIdempotencyKey(idempotencyKey)
                .orElse(null);

        if (existingRefund != null) {

            if (!existingRefund.getPayment().getId()
                    .equals(request.paymentId())
                    || existingRefund.getAmount().compareTo(request.amount()) != 0) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used for another refund");
            }

            return convertToRefundResponse(existingRefund);
        }

        Payment payment = paymentRepository
                .findByIdForUpdate(request.paymentId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment not found"));

        // Recheck idempotency after acquiring the payment lock.
        existingRefund = refundRepository
                .findByIdempotencyKey(idempotencyKey)
                .orElse(null);

        if (existingRefund != null) {

            if (!existingRefund.getPayment().getId()
                    .equals(request.paymentId())
                    || existingRefund.getAmount().compareTo(request.amount()) != 0) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used for another refund");
            }

            return convertToRefundResponse(existingRefund);
        }

        if (!"STRIPE".equalsIgnoreCase(payment.getPaymentMethod())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Refunds are supported only for Stripe payments");
        }

        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only successful payments can be refunded");
        }

        if (payment.getStripePaymentIntentId() == null
                || payment.getStripePaymentIntentId().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Stripe PaymentIntent ID is missing");
        }

        BigDecimal refundAmount = request.amount();

        long amountInSmallestUnit;

        try {
            amountInSmallestUnit =
                    refundAmount.movePointRight(2).longValueExact();

        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Refund amount cannot have more than two decimal places",
                    exception);
        }

        BigDecimal alreadyRefunded =
                refundRepository.getTotalRefundedOrPendingAmount(
                        payment.getId());

        if (alreadyRefunded == null) {
            alreadyRefunded = BigDecimal.ZERO;
        }

        BigDecimal remainingAmount =
                payment.getAmount().subtract(alreadyRefunded);

        if (refundAmount.compareTo(remainingAmount) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Refund amount exceeds the remaining refundable amount: "
                            + remainingAmount);
        }

        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setAmount(refundAmount);
        refund.setStatus(RefundStatus.PENDING);
        refund.setIdempotencyKey(idempotencyKey);
        refund.setCreatedAt(LocalDateTime.now());

        refund = refundRepository.save(refund);

        try {

            RefundCreateParams params =
                    RefundCreateParams.builder()
                            .setPaymentIntent(payment.getStripePaymentIntentId())
                            .setAmount(amountInSmallestUnit)
                            .build();

            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey(idempotencyKey)
                    .build();

            com.stripe.model.Refund stripeRefund =
                    stripeClient.v1()
                            .refunds()
                            .create(params, options);

            refund.setStripeRefundId(stripeRefund.getId());

            String stripeStatus = stripeRefund.getStatus();

            if ("succeeded".equalsIgnoreCase(stripeStatus)) {
                updateRefundStatusWithMetrics(refund, RefundStatus.SUCCEEDED);

            } else if ("failed".equalsIgnoreCase(stripeStatus)) {
                updateRefundStatusWithMetrics(refund, RefundStatus.FAILED);

            } else if ("canceled".equalsIgnoreCase(stripeStatus)) {
                updateRefundStatusWithMetrics(refund, RefundStatus.CANCELED);

            } else {
                updateRefundStatusWithMetrics(refund, RefundStatus.PENDING);
            }

            refundRepository.save(refund);

            if (refund.getStatus() == RefundStatus.SUCCEEDED) {

                List<Refund> successfulRefunds =
                        refundRepository.findByPayment_IdAndStatus(
                                payment.getId(),
                                RefundStatus.SUCCEEDED);

                BigDecimal totalRefunded = successfulRefunds.stream()
                        .map(Refund::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                if (totalRefunded.compareTo(payment.getAmount()) >= 0) {
                    payment.setStatus(PaymentStatus.REFUNDED);
                    paymentRepository.save(payment);
                }
            }

            return convertToRefundResponse(refund);

        } catch (StripeException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Stripe refund creation failed. Retry using the same Idempotency-Key.",
                    exception);
        }
    }

    // Process Stripe webhook events
    @Transactional
    public void processStripeWebhookEvent(Event event) {

        String eventId = event.getId();
        String eventType = event.getType();

        if (stripeWebhookEventRepository.existsByEventId(eventId)) {
            return;
        }

        // Checkout Session events
        if ("checkout.session.completed".equals(eventType)
                || "checkout.session.async_payment_succeeded".equals(eventType)
                || "checkout.session.async_payment_failed".equals(eventType)
                || "checkout.session.expired".equals(eventType)) {

            StripeObject stripeObject = event.getDataObjectDeserializer()
                    .getObject()
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Unable to deserialize Stripe Checkout event"));

            if (!(stripeObject instanceof Session session)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid Stripe Checkout session");
            }

            Payment payment = paymentRepository
                    .findByStripeSessionId(session.getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Payment not found for Stripe session"));

            if (session.getPaymentIntent() != null) {
                payment.setStripePaymentIntentId(session.getPaymentIntent());
            }

            if ("checkout.session.completed".equals(eventType)) {

                if ("paid".equals(session.getPaymentStatus())) {
                    updatePaymentStatusWithMetrics(payment, PaymentStatus.SUCCESS);
                    confirmOrderForPayment(payment);
                }

            } else if ("checkout.session.async_payment_succeeded".equals(eventType)) {

                updatePaymentStatusWithMetrics(payment, PaymentStatus.SUCCESS);
                confirmOrderForPayment(payment);

            } else if ("checkout.session.async_payment_failed".equals(eventType)
                    || "checkout.session.expired".equals(eventType)) {

                updatePaymentStatusWithMetrics(payment, PaymentStatus.FAILED);
            }

            paymentRepository.save(payment);
        }

        // PaymentIntent events
        else if ("payment_intent.succeeded".equals(eventType)
                || "payment_intent.payment_failed".equals(eventType)) {

            StripeObject stripeObject = event.getDataObjectDeserializer()
                    .getObject()
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Unable to deserialize PaymentIntent event"));

            if (!(stripeObject instanceof PaymentIntent paymentIntent)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid Stripe PaymentIntent");
            }

            Map<String, String> metadata = paymentIntent.getMetadata();

            String paymentId = metadata != null
                    ? metadata.get("paymentId")
                    : null;

            if (paymentId == null || paymentId.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Payment ID missing from PaymentIntent metadata");
            }

            Long databasePaymentId;

            try {
                databasePaymentId = Long.valueOf(paymentId);
            } catch (NumberFormatException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid payment ID in PaymentIntent metadata",
                        exception);
            }

            Payment payment = paymentRepository
                    .findById(databasePaymentId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Payment not found for PaymentIntent"));

            payment.setStripePaymentIntentId(paymentIntent.getId());

            if ("payment_intent.succeeded".equals(eventType)) {

                updatePaymentStatusWithMetrics(payment, PaymentStatus.SUCCESS);
                confirmOrderForPayment(payment);

            } else if ("payment_intent.payment_failed".equals(eventType)) {

                updatePaymentStatusWithMetrics(payment, PaymentStatus.FAILED);
            }

            paymentRepository.save(payment);
        }

        // Stripe Refund events
        else if ("refund.created".equals(eventType)
                || "refund.updated".equals(eventType)) {

            StripeObject stripeObject = event.getDataObjectDeserializer()
                    .getObject()
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Unable to deserialize Stripe refund event"));

            if (!(stripeObject instanceof com.stripe.model.Refund stripeRefund)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid Stripe Refund object");
            }

            updateRefundFromStripe(stripeRefund);
        }

        // Save event after successful processing
        StripeWebhookEvent webhookEvent =
                new StripeWebhookEvent(eventId, eventType);

        stripeWebhookEventRepository.save(webhookEvent);
    }

    // Synchronize local refund status with Stripe
    private void updateRefundFromStripe(
            com.stripe.model.Refund stripeRefund) {

        Refund refund = refundRepository
                .findByStripeRefundId(stripeRefund.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Local refund not found for Stripe refund: "
                                + stripeRefund.getId()));

        String stripeStatus = stripeRefund.getStatus();

        if ("succeeded".equalsIgnoreCase(stripeStatus)) {
            updateRefundStatusWithMetrics(refund, RefundStatus.SUCCEEDED);

        } else if ("failed".equalsIgnoreCase(stripeStatus)) {
            updateRefundStatusWithMetrics(refund, RefundStatus.FAILED);

        } else if ("canceled".equalsIgnoreCase(stripeStatus)) {
            updateRefundStatusWithMetrics(refund, RefundStatus.CANCELED);

        } else {
            updateRefundStatusWithMetrics(refund, RefundStatus.PENDING);
        }

        refundRepository.save(refund);

        Payment payment = refund.getPayment();

        List<Refund> successfulRefunds =
                refundRepository.findByPayment_IdAndStatus(
                        payment.getId(),
                        RefundStatus.SUCCEEDED);

        BigDecimal totalSuccessfulRefunds = successfulRefunds.stream()
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalSuccessfulRefunds.compareTo(payment.getAmount()) >= 0) {
            payment.setStatus(PaymentStatus.REFUNDED);
            paymentRepository.save(payment);
        }
    }

    // Confirm order after successful payment
    private void confirmOrderForPayment(Payment payment) {

        Order order = orderRepository.findById(
                payment.getOrder().getId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found for payment"));

        if (order.getStatus() == OrderStatus.PENDING) {
            order.setStatus(OrderStatus.CONFIRMED);
            orderRepository.save(order);
        }
    }

    // Get logged-in user's payments
    @Transactional(readOnly = true)
    public List<PaymentResponse> getMyPayments(
            Authentication authentication) {

        User user = getUser(authentication);

        return paymentRepository.findByOrder_User(user)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get all payments
    @Transactional(readOnly = true)
    public List<PaymentResponse> getAllPayments() {

        return paymentRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Update payment status manually
    @Transactional
    public PaymentResponse updatePaymentStatus(
            Long paymentId,
            PaymentStatus status) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment not found"));

        if ("STRIPE".equalsIgnoreCase(payment.getPaymentMethod())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Stripe payment status must be updated through verified webhooks");
        }

        updatePaymentStatusWithMetrics(payment, status);

        return convertToResponse(paymentRepository.save(payment));
    }

    // Find logged-in user
    private User getUser(Authentication authentication) {

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"));
    }

    // Convert Payment entity to response DTO
    private PaymentResponse convertToResponse(Payment payment) {

        return new PaymentResponse(
                payment.getId(),
                payment.getOrder().getId(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getStatus(),
                payment.getPaymentDate()
        );
    }

    // Convert Refund entity to response DTO
    private RefundResponse convertToRefundResponse(Refund refund) {

        return new RefundResponse(
                refund.getId(),
                refund.getPayment().getId(),
                refund.getAmount(),
                refund.getStripeRefundId(),
                refund.getStatus(),
                refund.getCreatedAt()
        );
    }

    // Run metric updates only after the database transaction commits
    private void incrementMetricAfterCommit(Runnable metricUpdate) {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            metricUpdate.run();
                        }
                    }
            );

        } else {
            metricUpdate.run();
        }
    }

    // Update payment status and count genuine status transitions
    private void updatePaymentStatusWithMetrics(
            Payment payment,
            PaymentStatus newStatus) {

        PaymentStatus oldStatus = payment.getStatus();

        if (oldStatus == newStatus) {
            return;
        }

        // Do not downgrade a fully refunded payment.
        if (oldStatus == PaymentStatus.REFUNDED) {
            return;
        }

        // Do not allow a late failure event to downgrade a successful payment.
        if (oldStatus == PaymentStatus.SUCCESS
                && newStatus == PaymentStatus.FAILED) {
            return;
        }

        payment.setStatus(newStatus);

        if (newStatus == PaymentStatus.SUCCESS) {

            incrementMetricAfterCommit(
                    ecommerceMetricsService::incrementSuccessfulPayments
            );

        } else if (newStatus == PaymentStatus.FAILED) {

            incrementMetricAfterCommit(
                    ecommerceMetricsService::incrementFailedPayments
            );
        }
    }

    // Update refund status and count successful refunds only once
    private void updateRefundStatusWithMetrics(
            Refund refund,
            RefundStatus newStatus) {

        RefundStatus oldStatus = refund.getStatus();

        if (oldStatus == newStatus) {
            return;
        }

        refund.setStatus(newStatus);

        if (newStatus == RefundStatus.SUCCEEDED
                && oldStatus != RefundStatus.SUCCEEDED) {

            incrementMetricAfterCommit(
                    ecommerceMetricsService::incrementRefundsProcessed
            );
        }
    }
}
