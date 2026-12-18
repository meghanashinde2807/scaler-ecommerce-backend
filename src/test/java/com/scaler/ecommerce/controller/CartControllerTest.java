
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.AddToCartRequest;
import com.scaler.ecommerce.dto.CartResponse;
import com.scaler.ecommerce.dto.UpdateCartItemRequest;
import com.scaler.ecommerce.service.CartService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartControllerTest {

    @Mock
    private CartService cartService;

    @Mock
    private AddToCartRequest addToCartRequest;

    @Mock
    private UpdateCartItemRequest updateCartItemRequest;

    @Mock
    private CartResponse cartResponse;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private CartController cartController;

    @Test
    void addToCartSuccessfully() {

        when(cartService.addToCart(addToCartRequest, authentication))
                .thenReturn(cartResponse);

        ResponseEntity<CartResponse> response =
                cartController.addToCart(
                        addToCartRequest,
                        authentication
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(cartResponse, response.getBody());

        verify(cartService).addToCart(
                addToCartRequest,
                authentication
        );
    }

    @Test
    void addToCartPropagatesServiceException() {

        when(cartService.addToCart(addToCartRequest, authentication))
                .thenThrow(new RuntimeException("Unable to add item"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> cartController.addToCart(
                        addToCartRequest,
                        authentication
                )
        );

        assertEquals("Unable to add item", exception.getMessage());

        verify(cartService).addToCart(
                addToCartRequest,
                authentication
        );
    }

    @Test
    void getCartSuccessfully() {

        when(cartService.getCart(authentication))
                .thenReturn(cartResponse);

        ResponseEntity<CartResponse> response =
                cartController.getCart(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(cartResponse, response.getBody());

        verify(cartService).getCart(authentication);
    }

    @Test
    void getCartPropagatesServiceException() {

        when(cartService.getCart(authentication))
                .thenThrow(new RuntimeException("Unable to retrieve cart"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> cartController.getCart(authentication)
        );

        assertEquals("Unable to retrieve cart", exception.getMessage());

        verify(cartService).getCart(authentication);
    }

    @Test
    void updateQuantitySuccessfully() {

        Long productId = 1L;

        when(cartService.updateQuantity(
                productId,
                updateCartItemRequest,
                authentication
        )).thenReturn(cartResponse);

        ResponseEntity<CartResponse> response =
                cartController.updateQuantity(
                        productId,
                        updateCartItemRequest,
                        authentication
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(cartResponse, response.getBody());

        verify(cartService).updateQuantity(
                productId,
                updateCartItemRequest,
                authentication
        );
    }

    @Test
    void updateQuantityPropagatesServiceException() {

        Long productId = 999L;

        when(cartService.updateQuantity(
                productId,
                updateCartItemRequest,
                authentication
        )).thenThrow(new RuntimeException("Unable to update quantity"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> cartController.updateQuantity(
                        productId,
                        updateCartItemRequest,
                        authentication
                )
        );

        assertEquals(
                "Unable to update quantity",
                exception.getMessage()
        );

        verify(cartService).updateQuantity(
                productId,
                updateCartItemRequest,
                authentication
        );
    }

    @Test
    void removeItemSuccessfully() {

        Long productId = 1L;

        when(cartService.removeItem(productId, authentication))
                .thenReturn(cartResponse);

        ResponseEntity<CartResponse> response =
                cartController.removeItem(
                        productId,
                        authentication
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(cartResponse, response.getBody());

        verify(cartService).removeItem(productId, authentication);
    }

    @Test
    void removeItemPropagatesServiceException() {

        Long productId = 999L;

        when(cartService.removeItem(productId, authentication))
                .thenThrow(new RuntimeException("Unable to remove item"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> cartController.removeItem(
                        productId,
                        authentication
                )
        );

        assertEquals("Unable to remove item", exception.getMessage());

        verify(cartService).removeItem(productId, authentication);
    }

    @Test
    void clearCartSuccessfully() {

        doNothing().when(cartService).clearCart(authentication);

        ResponseEntity<Void> response =
                cartController.clearCart(authentication);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        verify(cartService).clearCart(authentication);
    }

    @Test
    void clearCartPropagatesServiceException() {

        doThrow(new RuntimeException("Unable to clear cart"))
                .when(cartService)
                .clearCart(authentication);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> cartController.clearCart(authentication)
        );

        assertEquals("Unable to clear cart", exception.getMessage());

        verify(cartService).clearCart(authentication);
    }
}
