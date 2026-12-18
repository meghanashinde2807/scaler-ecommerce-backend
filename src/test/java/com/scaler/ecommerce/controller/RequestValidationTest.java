
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.config.SecurityConfig;
import com.scaler.ecommerce.security.JwtAuthenticationFilter;
import com.scaler.ecommerce.service.AuthService;
import com.scaler.ecommerce.service.ProductService;
import com.scaler.ecommerce.util.JwtUtil;

import io.jsonwebtoken.Claims;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        AuthController.class,
        ProductController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
class RequestValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private ProductService productService;

    @MockBean
    private JwtUtil jwtUtil;

    private void mockAdminJwt(String token) {

        Claims claims = mock(Claims.class);

        when(jwtUtil.extractAllClaims(token)).thenReturn(claims);
        when(claims.getSubject()).thenReturn("admin@test.com");
        when(claims.get("role", String.class)).thenReturn("ADMIN");
    }

    // ---------------- REGISTER VALIDATION ----------------

    @Test
    void registerFailsWhenNameIsMissing() throws Exception {

        String request = """
                {
                    "name": "",
                    "email": "customer@test.com",
                    "password": "password123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void registerFailsWhenEmailIsInvalid() throws Exception {

        String request = """
                {
                    "name": "Customer",
                    "email": "invalid-email",
                    "password": "password123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void registerFailsWhenPasswordIsTooShort() throws Exception {

        String request = """
                {
                    "name": "Customer",
                    "email": "customer@test.com",
                    "password": "123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    // ---------------- LOGIN VALIDATION ----------------

    @Test
    void loginFailsWhenEmailIsInvalid() throws Exception {

        String request = """
                {
                    "email": "invalid-email",
                    "password": "password123"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void loginFailsWhenPasswordIsMissing() throws Exception {

        String request = """
                {
                    "email": "customer@test.com",
                    "password": ""
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    // ---------------- PRODUCT VALIDATION ----------------

    @Test
    void createProductFailsWhenNameIsMissing() throws Exception {

        String token = "admin-validation-token";
        mockAdminJwt(token);

        String request = """
                {
                    "name": "",
                    "description": "Product description",
                    "price": 100.00,
                    "stockQuantity": 10,
                    "categoryId": 1
                }
                """;

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void createProductFailsWhenDescriptionIsMissing() throws Exception {

        String token = "admin-validation-token";
        mockAdminJwt(token);

        String request = """
                {
                    "name": "Laptop",
                    "description": "",
                    "price": 100.00,
                    "stockQuantity": 10,
                    "categoryId": 1
                }
                """;

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void createProductFailsWhenPriceIsMissing() throws Exception {

        String token = "admin-validation-token";
        mockAdminJwt(token);

        String request = """
                {
                    "name": "Laptop",
                    "description": "Product description",
                    "stockQuantity": 10,
                    "categoryId": 1
                }
                """;

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void createProductFailsWhenPriceIsZero() throws Exception {

        String token = "admin-validation-token";
        mockAdminJwt(token);

        String request = """
                {
                    "name": "Laptop",
                    "description": "Product description",
                    "price": 0,
                    "stockQuantity": 10,
                    "categoryId": 1
                }
                """;

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void createProductFailsWhenStockQuantityIsNegative() throws Exception {

        String token = "admin-validation-token";
        mockAdminJwt(token);

        String request = """
                {
                    "name": "Laptop",
                    "description": "Product description",
                    "price": 100.00,
                    "stockQuantity": -5,
                    "categoryId": 1
                }
                """;

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void createProductFailsWhenCategoryIdIsMissing() throws Exception {

        String token = "admin-validation-token";
        mockAdminJwt(token);

        String request = """
                {
                    "name": "Laptop",
                    "description": "Product description",
                    "price": 100.00,
                    "stockQuantity": 10
                }
                """;

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void updateProductFailsWhenNameIsMissing() throws Exception {

        String token = "admin-validation-token";
        mockAdminJwt(token);

        String request = """
                {
                    "name": "",
                    "description": "Product description",
                    "price": 100.00,
                    "stockQuantity": 10,
                    "categoryId": 1
                }
                """;

        mockMvc.perform(put("/api/products/1")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }
}
