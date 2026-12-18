
package com.scaler.ecommerce.security;

import com.scaler.ecommerce.config.SecurityConfig;
import com.scaler.ecommerce.controller.AuthController;
import com.scaler.ecommerce.controller.OrderController;
import com.scaler.ecommerce.controller.ProductController;
import com.scaler.ecommerce.controller.StripeWebhookController;
import com.scaler.ecommerce.service.AuthService;
import com.scaler.ecommerce.service.OrderService;
import com.scaler.ecommerce.service.PaymentService;
import com.scaler.ecommerce.service.ProductService;
import com.scaler.ecommerce.util.JwtUtil;

import io.jsonwebtoken.Claims;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        AuthController.class,
        OrderController.class,
        ProductController.class,
        StripeWebhookController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private AuthService authService;

    @MockBean
    private OrderService orderService;

    @MockBean
    private ProductService productService;

    @MockBean
    private PaymentService paymentService;

    private void mockValidJwt(String token, String email, String role) {
        Claims claims = mock(Claims.class);

        when(jwtUtil.extractAllClaims(token)).thenReturn(claims);
        when(claims.getSubject()).thenReturn(email);
        when(claims.get("role", String.class)).thenReturn(role);
    }

    @Test
    void protectedEndpointReturnsUnauthorizedWithoutJwt() throws Exception {

        mockMvc.perform(get("/api/orders/my-orders"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(orderService);
    }

    @Test
    void protectedEndpointReturnsUnauthorizedWithInvalidJwt() throws Exception {

        String token = "invalid-token";

        when(jwtUtil.extractAllClaims(token))
                .thenThrow(new RuntimeException("Invalid token"));

        mockMvc.perform(get("/api/orders/my-orders")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(orderService);
    }

    @Test
    void protectedEndpointReturnsUnauthorizedWhenJwtIsEmpty() throws Exception {

        mockMvc.perform(get("/api/orders/my-orders")
                        .header("Authorization", "Bearer "))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(orderService);
    }

    @Test
    void protectedEndpointReturnsUnauthorizedWhenJwtRoleIsMissing() throws Exception {

        String token = "token-without-role";

        Claims claims = mock(Claims.class);

        when(jwtUtil.extractAllClaims(token)).thenReturn(claims);
        when(claims.getSubject()).thenReturn("customer@test.com");
        when(claims.get("role", String.class)).thenReturn(null);

        mockMvc.perform(get("/api/orders/my-orders")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(orderService);
    }

    @Test
    void customerCanAccessOwnOrders() throws Exception {

        String token = "valid-customer-token";

        mockValidJwt(token, "customer@test.com", "CUSTOMER");

        when(orderService.getMyOrders(any(Authentication.class)))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/orders/my-orders")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(orderService).getMyOrders(any(Authentication.class));
    }

    @Test
    void customerCannotAccessAdminOrdersEndpoint() throws Exception {

        String token = "valid-customer-token";

        mockValidJwt(token, "customer@test.com", "CUSTOMER");

        mockMvc.perform(get("/api/orders")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        verifyNoInteractions(orderService);
    }

    @Test
    void adminCanAccessAllOrders() throws Exception {

        String token = "valid-admin-token";

        mockValidJwt(token, "admin@test.com", "ADMIN");

        when(orderService.getAllOrders())
                .thenReturn(List.of());

        mockMvc.perform(get("/api/orders")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(orderService).getAllOrders();
    }

    @Test
    void publicAuthenticationEndpointDoesNotRequireJwt() throws Exception {

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void stripeWebhookEndpointDoesNotRequireJwt() throws Exception {

        mockMvc.perform(post("/api/webhooks/stripe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .header("Stripe-Signature", "invalid-signature"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(paymentService);
    }
}
