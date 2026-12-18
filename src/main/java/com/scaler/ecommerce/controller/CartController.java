
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.AddToCartRequest;
import com.scaler.ecommerce.dto.CartResponse;
import com.scaler.ecommerce.dto.UpdateCartItemRequest;
import com.scaler.ecommerce.service.CartService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addToCart(
            @Valid @RequestBody AddToCartRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                cartService.addToCart(request, authentication));
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(
            Authentication authentication) {

        return ResponseEntity.ok(
                cartService.getCart(authentication));
    }

    @PutMapping("/items/{productId}")
    public ResponseEntity<CartResponse> updateQuantity(
            @PathVariable Long productId,
            @Valid @RequestBody UpdateCartItemRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                cartService.updateQuantity(
                        productId, request, authentication));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<CartResponse> removeItem(
            @PathVariable Long productId,
            Authentication authentication) {

        return ResponseEntity.ok(
                cartService.removeItem(productId, authentication));
    }

    @DeleteMapping
    public ResponseEntity<Void> clearCart(
            Authentication authentication) {

        cartService.clearCart(authentication);
        return ResponseEntity.noContent().build();
    }
}
