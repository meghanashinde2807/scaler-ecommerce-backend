
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.entity.Payment;
import com.scaler.ecommerce.entity.PaymentStatus;
import com.scaler.ecommerce.repository.PaymentRepository;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.checkout.Session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PaymentReconciliationService {

    private static final Logger logger =
            LoggerFactory.getLogger(PaymentReconciliationService.class);

    private final PaymentRepository paymentRepository;
    private final StripeClient stripeClient;

    public PaymentReconciliationService(
            PaymentRepository paymentRepository,
            StripeClient stripeClient) {

        this.paymentRepository = paymentRepository;
        this.stripeClient = stripeClient;
    }

    // Run reconciliation every 60 seconds
    @Scheduled(fixedDelay = 60000)
    public void reconcilePendingPayments() {

        logger.info("Starting Stripe payment reconciliation");

        List<Payment> pendingPayments =
                paymentRepository.findByPaymentMethodAndStatus(
                        "STRIPE",
                        PaymentStatus.PENDING
                );

        logger.info(
                "Found {} pending Stripe payments",
                pendingPayments.size()
        );

        for (Payment payment : pendingPayments) {

            try {
                reconcilePayment(payment);

            } catch (StripeException exception) {

                logger.error(
                        "Stripe reconciliation failed for payment ID {}",
                        payment.getId(),
                        exception
                );

            } catch (Exception exception) {

                logger.error(
                        "Unexpected reconciliation error for payment ID {}",
                        payment.getId(),
                        exception
                );
            }
        }

        logger.info("Stripe payment reconciliation completed");
    }

    @Transactional
    public void reconcilePayment(Payment payment)
            throws StripeException {

        // Avoid updating payments already finalized by a webhook
        if (payment.getStatus() != PaymentStatus.PENDING) {
            logger.info(
                    "Skipping payment ID {} because status is {}",
                    payment.getId(),
                    payment.getStatus()
            );
            return;
        }

        String sessionId = payment.getStripeSessionId();

        if (sessionId == null || sessionId.isBlank()) {

            logger.warn(
                    "No Stripe session ID for payment ID {}",
                    payment.getId()
            );
            return;
        }

        boolean updated = false;

        // Retrieve Stripe Checkout Session
        Session session = stripeClient.v1()
                .checkout()
                .sessions()
                .retrieve(sessionId);

        String sessionStatus = session.getStatus();
        String checkoutPaymentStatus = session.getPaymentStatus();

        logger.info(
                "Payment ID {}: sessionStatus={}, paymentStatus={}",
                payment.getId(),
                sessionStatus,
                checkoutPaymentStatus
        );

        // Checkout completed and paid
        if ("complete".equals(sessionStatus)
                && "paid".equals(checkoutPaymentStatus)) {

            payment.setStatus(PaymentStatus.SUCCESS);
            updated = true;
        }

        // Checkout session expired
        else if ("expired".equals(sessionStatus)) {

            payment.setStatus(PaymentStatus.FAILED);
            updated = true;
        }

        // Retrieve PaymentIntent
        String paymentIntentId = session.getPaymentIntent();

        if (paymentIntentId != null
                && !paymentIntentId.isBlank()) {

            if (!paymentIntentId.equals(
                    payment.getStripePaymentIntentId())) {

                payment.setStripePaymentIntentId(paymentIntentId);
                updated = true;
            }

            PaymentIntent paymentIntent = stripeClient.v1()
                    .paymentIntents()
                    .retrieve(paymentIntentId);

            String intentStatus = paymentIntent.getStatus();

            logger.info(
                    "Payment ID {}: Stripe PaymentIntent status={}",
                    payment.getId(),
                    intentStatus
            );

            // Successful payment
            if ("succeeded".equals(intentStatus)) {

                payment.setStatus(PaymentStatus.SUCCESS);
                updated = true;
            }

            // Canceled payment
            else if ("canceled".equals(intentStatus)) {

                payment.setStatus(PaymentStatus.FAILED);
                updated = true;
            }

            /*
             * requires_payment_method:
             * The previous card attempt may have failed.
             * Checkout may still allow another attempt.
             * Keep the local payment PENDING.
             */
        }

        // Persist changes
        if (updated) {

            paymentRepository.save(payment);

            logger.info(
                    "Reconciled payment ID {} with status {}",
                    payment.getId(),
                    payment.getStatus()
            );

        } else {

            logger.info(
                    "Payment ID {} remains PENDING; awaiting final Stripe status",
                    payment.getId()
            );
        }
    }
}
