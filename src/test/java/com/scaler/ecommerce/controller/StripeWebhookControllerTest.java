
package com.scaler.ecommerce.controller;

import com.google.gson.JsonSyntaxException;
import com.scaler.ecommerce.service.PaymentService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StripeWebhookControllerTest {

    @Mock
    private PaymentService paymentService;

    @Mock
    private Event event;

    @InjectMocks
    private StripeWebhookController stripeWebhookController;

    private final String payload = "{\"id\":\"evt_test123\"}";
    private final String signature = "test-signature";
    private final String webhookSecret = "whsec_test_secret";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                stripeWebhookController,
                "endpointSecret",
                webhookSecret
        );
    }

    @Test
    void handleStripeWebhookSuccessfully() throws Exception {

        when(event.getId()).thenReturn("evt_test123");
        when(event.getType()).thenReturn("payment_intent.succeeded");

        try (MockedStatic<Webhook> webhookMock = mockStatic(Webhook.class)) {

            webhookMock.when(() ->
                    Webhook.constructEvent(
                            payload,
                            signature,
                            webhookSecret
                    )
            ).thenReturn(event);

            ResponseEntity<String> response =
                    stripeWebhookController.handleStripeWebhook(
                            payload,
                            signature
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(
                    "Webhook processed successfully",
                    response.getBody()
            );

            verify(paymentService).processStripeWebhookEvent(event);
        }
    }

    @Test
    void handleStripeWebhookFailsWhenSignatureIsInvalid() throws Exception {

        SignatureVerificationException signatureException =
                mock(SignatureVerificationException.class);

        try (MockedStatic<Webhook> webhookMock = mockStatic(Webhook.class)) {

            webhookMock.when(() ->
                    Webhook.constructEvent(
                            payload,
                            signature,
                            webhookSecret
                    )
            ).thenThrow(signatureException);

            ResponseEntity<String> response =
                    stripeWebhookController.handleStripeWebhook(
                            payload,
                            signature
                    );

            assertEquals(
                    HttpStatus.BAD_REQUEST,
                    response.getStatusCode()
            );

            assertEquals(
                    "Invalid Stripe webhook signature",
                    response.getBody()
            );

            verifyNoInteractions(paymentService);
        }
    }

    @Test
    void handleStripeWebhookFailsWhenPayloadIsInvalid() throws Exception {

        try (MockedStatic<Webhook> webhookMock = mockStatic(Webhook.class)) {

            webhookMock.when(() ->
                    Webhook.constructEvent(
                            payload,
                            signature,
                            webhookSecret
                    )
            ).thenThrow(new JsonSyntaxException("Invalid JSON"));

            ResponseEntity<String> response =
                    stripeWebhookController.handleStripeWebhook(
                            payload,
                            signature
                    );

            assertEquals(
                    HttpStatus.BAD_REQUEST,
                    response.getStatusCode()
            );

            assertEquals(
                    "Invalid webhook payload",
                    response.getBody()
            );

            verifyNoInteractions(paymentService);
        }
    }

    @Test
    void handleStripeWebhookFailsWhenPayloadArgumentIsInvalid() throws Exception {

        try (MockedStatic<Webhook> webhookMock = mockStatic(Webhook.class)) {

            webhookMock.when(() ->
                    Webhook.constructEvent(
                            payload,
                            signature,
                            webhookSecret
                    )
            ).thenThrow(new IllegalArgumentException("Invalid payload"));

            ResponseEntity<String> response =
                    stripeWebhookController.handleStripeWebhook(
                            payload,
                            signature
                    );

            assertEquals(
                    HttpStatus.BAD_REQUEST,
                    response.getStatusCode()
            );

            assertEquals(
                    "Invalid webhook payload",
                    response.getBody()
            );

            verifyNoInteractions(paymentService);
        }
    }

    @Test
    void handleStripeWebhookReturnsInternalServerErrorWhenProcessingFails()
            throws Exception {

        when(event.getId()).thenReturn("evt_test123");
        when(event.getType()).thenReturn("payment_intent.succeeded");

        doThrow(new RuntimeException("Database processing failed"))
                .when(paymentService)
                .processStripeWebhookEvent(event);

        try (MockedStatic<Webhook> webhookMock = mockStatic(Webhook.class)) {

            webhookMock.when(() ->
                    Webhook.constructEvent(
                            payload,
                            signature,
                            webhookSecret
                    )
            ).thenReturn(event);

            ResponseEntity<String> response =
                    stripeWebhookController.handleStripeWebhook(
                            payload,
                            signature
                    );

            assertEquals(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    response.getStatusCode()
            );

            assertEquals(
                    "Webhook processing failed",
                    response.getBody()
            );

            verify(paymentService).processStripeWebhookEvent(event);
        }
    }
}
