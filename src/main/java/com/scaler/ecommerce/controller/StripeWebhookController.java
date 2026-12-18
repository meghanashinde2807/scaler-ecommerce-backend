
package com.scaler.ecommerce.controller;

import com.google.gson.JsonSyntaxException;
import com.scaler.ecommerce.service.PaymentService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StripeWebhookController {

    private static final Logger logger =
            LoggerFactory.getLogger(StripeWebhookController.class);

    private final PaymentService paymentService;

    @Value("${stripe.webhook.secret}")
    private String endpointSecret;

    public StripeWebhookController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping({
            "/api/webhooks/stripe",
            "/api/payments/webhook"
    })
    public ResponseEntity<String> handleStripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {

        Event event;

        // Step 1: Verify Stripe webhook signature
        try {
            event = Webhook.constructEvent(
                    payload,
                    sigHeader,
                    endpointSecret
            );

        } catch (SignatureVerificationException e) {

            logger.error("Invalid Stripe webhook signature", e);

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("Invalid Stripe webhook signature");

        } catch (JsonSyntaxException | IllegalArgumentException e) {

            logger.error("Invalid Stripe webhook payload", e);

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("Invalid webhook payload");
        }

        // Step 2: Process verified Stripe event
        try {

            logger.info(
                    "Received Stripe webhook: eventId={}, eventType={}",
                    event.getId(),
                    event.getType()
            );

            paymentService.processStripeWebhookEvent(event);

            logger.info(
                    "Successfully processed Stripe webhook: eventId={}, eventType={}",
                    event.getId(),
                    event.getType()
            );

            return ResponseEntity.ok("Webhook processed successfully");

        } catch (Exception e) {

            logger.error(
                    "Stripe webhook processing failed: eventId={}, eventType={}, error={}",
                    event.getId(),
                    event.getType(),
                    e.getMessage(),
                    e
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Webhook processing failed");
        }
    }
}
