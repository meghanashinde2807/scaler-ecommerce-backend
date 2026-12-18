
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.LoginRequest;
import com.scaler.ecommerce.dto.LoginResponse;
import com.scaler.ecommerce.dto.RegisterRequest;
import com.scaler.ecommerce.service.AuthService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @Mock
    private RegisterRequest registerRequest;

    @Mock
    private LoginRequest loginRequest;

    @Mock
    private LoginResponse loginResponse;

    @InjectMocks
    private AuthController authController;

    @Test
    void registerSuccessfully() {

        ResponseEntity<Map<String, String>> response =
                authController.register(registerRequest);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());

        assertEquals(
                Map.of("message", "User registered successfully"),
                response.getBody()
        );

        verify(authService).register(registerRequest);
    }

    @Test
    void registerPropagatesServiceException() {

        doThrow(new RuntimeException("Registration failed"))
                .when(authService)
                .register(registerRequest);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authController.register(registerRequest)
        );

        assertEquals("Registration failed", exception.getMessage());

        verify(authService).register(registerRequest);
    }

    @Test
    void loginSuccessfully() {

        when(authService.login(loginRequest))
                .thenReturn(loginResponse);

        ResponseEntity<LoginResponse> response =
                authController.login(loginRequest);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(loginResponse, response.getBody());

        verify(authService).login(loginRequest);
    }

    @Test
    void loginPropagatesServiceException() {

        when(authService.login(loginRequest))
                .thenThrow(new RuntimeException("Invalid credentials"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authController.login(loginRequest)
        );

        assertEquals("Invalid credentials", exception.getMessage());

        verify(authService).login(loginRequest);
    }
}
