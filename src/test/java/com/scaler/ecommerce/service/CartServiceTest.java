
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.AddToCartRequest;
import com.scaler.ecommerce.dto.CartResponse;
import com.scaler.ecommerce.dto.UpdateCartItemRequest;
import com.scaler.ecommerce.entity.Cart;
import com.scaler.ecommerce.entity.CartItem;
import com.scaler.ecommerce.entity.Product;
import com.scaler.ecommerce.entity.User;
import com.scaler.ecommerce.repository.CartItemRepository;
import com.scaler.ecommerce.repository.CartRepository;
import com.scaler.ecommerce.repository.ProductRepository;
import com.scaler.ecommerce.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private Authentication authentication;

    @Mock
    private User user;

    @Mock
    private Product product;

    @InjectMocks
    private CartService cartService;

    private Cart cart;
    private CartItem cartItem;

    @BeforeEach
    void setUp() {
        cart = new Cart();
        cart.setId(100L);
        cart.setUser(user);
        cart.setItems(new ArrayList<>());

        cartItem = new CartItem();
        cartItem.setCart(cart);
        cartItem.setProduct(product);
        cartItem.setQuantity(2);
    }

    private void stubExistingUserAndCart() {
        when(authentication.getName())
                .thenReturn("customer@test.com");

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));

        when(cartRepository.findByUser(user))
                .thenReturn(Optional.of(cart));
    }

    private void stubUserOnly() {
        when(authentication.getName())
                .thenReturn("customer@test.com");

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(user));
    }

    private void stubUserResponse() {
        when(user.getId()).thenReturn(1L);
    }

    private void stubProductLookup() {
        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        when(product.getStockQuantity()).thenReturn(10);
    }

    private void stubProductResponse() {
        when(product.getId()).thenReturn(10L);
        when(product.getName()).thenReturn("Laptop");
        when(product.getPrice()).thenReturn(new BigDecimal("50000.00"));
    }

    // ADD TO CART

    @Test
    void addToCartSuccessfully() {
        stubExistingUserAndCart();
        stubUserResponse();
        stubProductLookup();
        stubProductResponse();

        when(cartItemRepository.findByCartAndProduct(cart, product))
                .thenReturn(Optional.empty());

        when(cartItemRepository.save(any(CartItem.class)))
                .thenAnswer(invocation -> {
                    CartItem item = invocation.getArgument(0);
                    cart.getItems().add(item);
                    return item;
                });

        CartResponse response = cartService.addToCart(
                new AddToCartRequest(10L, 2),
                authentication
        );

        assertNotNull(response);
        assertEquals(100L, response.cartId());
        assertEquals(1L, response.userId());
        assertEquals(1, response.items().size());
        assertEquals(2, response.items().get(0).quantity());
        assertEquals(
                new BigDecimal("100000.00"),
                response.totalAmount()
        );

        verify(cartItemRepository).save(any(CartItem.class));
    }

    @Test
    void addToCartCreatesNewCartSuccessfully() {
        stubUserOnly();
        stubUserResponse();
        stubProductLookup();
        stubProductResponse();

        when(cartRepository.findByUser(user))
                .thenReturn(Optional.empty());

        when(cartRepository.save(any(Cart.class)))
                .thenAnswer(invocation -> {
                    Cart newCart = invocation.getArgument(0);
                    newCart.setId(100L);
                    newCart.setItems(new ArrayList<>());
                    return newCart;
                });

        when(cartItemRepository.findByCartAndProduct(any(), eq(product)))
                .thenReturn(Optional.empty());

        when(cartItemRepository.save(any(CartItem.class)))
                .thenAnswer(invocation -> {
                    CartItem item = invocation.getArgument(0);
                    item.getCart().getItems().add(item);
                    return item;
                });

        CartResponse response = cartService.addToCart(
                new AddToCartRequest(10L, 1),
                authentication
        );

        assertNotNull(response);
        assertEquals(1, response.items().size());
        assertEquals(1, response.items().get(0).quantity());

        verify(cartRepository).save(any(Cart.class));
    }

    @Test
    void addSameProductToCartIncreasesQuantity() {
        stubExistingUserAndCart();
        stubUserResponse();
        stubProductLookup();
        stubProductResponse();

        cartItem.setQuantity(2);
        cart.getItems().add(cartItem);

        when(cartItemRepository.findByCartAndProduct(cart, product))
                .thenReturn(Optional.of(cartItem));

        when(cartItemRepository.save(any(CartItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.addToCart(
                new AddToCartRequest(10L, 3),
                authentication
        );

        assertEquals(5, cartItem.getQuantity());
        assertEquals(5, response.items().get(0).quantity());

        verify(cartItemRepository).save(cartItem);
    }

    @Test
    void addToCartFailsWhenUserDoesNotExist() {
        when(authentication.getName())
                .thenReturn("customer@test.com");

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.addToCart(
                        new AddToCartRequest(10L, 1),
                        authentication
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(cartRepository, productRepository);
    }

    @Test
    void addToCartFailsWhenProductDoesNotExist() {
        stubExistingUserAndCart();

        when(productRepository.findById(10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.addToCart(
                        new AddToCartRequest(10L, 1),
                        authentication
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void addToCartFailsWhenStockIsInsufficient() {
        stubExistingUserAndCart();
        stubProductLookup();

        when(cartItemRepository.findByCartAndProduct(cart, product))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.addToCart(
                        new AddToCartRequest(10L, 11),
                        authentication
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void addToCartFailsWhenCombinedQuantityExceedsStock() {
        stubExistingUserAndCart();
        stubProductLookup();

        cartItem.setQuantity(8);

        when(cartItemRepository.findByCartAndProduct(cart, product))
                .thenReturn(Optional.of(cartItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.addToCart(
                        new AddToCartRequest(10L, 3),
                        authentication
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(cartItemRepository, never()).save(any());
    }

    // GET CART

    @Test
    void getCartSuccessfully() {
        stubExistingUserAndCart();
        stubUserResponse();
        stubProductResponse();

        cart.getItems().add(cartItem);

        CartResponse response = cartService.getCart(authentication);

        assertNotNull(response);
        assertEquals(100L, response.cartId());
        assertEquals(1L, response.userId());
        assertEquals(1, response.items().size());
        assertEquals("Laptop", response.items().get(0).productName());
        assertEquals(2, response.items().get(0).quantity());
        assertEquals(
                new BigDecimal("100000.00"),
                response.totalAmount()
        );
    }

    @Test
    void getCartReturnsEmptyCartWhenNoItemsExist() {
        stubExistingUserAndCart();
        stubUserResponse();

        CartResponse response = cartService.getCart(authentication);

        assertNotNull(response);
        assertTrue(response.items().isEmpty());
        assertEquals(BigDecimal.ZERO, response.totalAmount());
    }

    @Test
    void getCartCreatesCartWhenCartDoesNotExist() {
        stubUserOnly();
        stubUserResponse();

        when(cartRepository.findByUser(user))
                .thenReturn(Optional.empty());

        when(cartRepository.save(any(Cart.class)))
                .thenAnswer(invocation -> {
                    Cart newCart = invocation.getArgument(0);
                    newCart.setId(100L);
                    newCart.setItems(new ArrayList<>());
                    return newCart;
                });

        CartResponse response = cartService.getCart(authentication);

        assertNotNull(response);
        assertTrue(response.items().isEmpty());
        assertEquals(BigDecimal.ZERO, response.totalAmount());

        verify(cartRepository).save(any(Cart.class));
    }

    // UPDATE QUANTITY

    @Test
    void updateQuantitySuccessfully() {
        stubExistingUserAndCart();
        stubUserResponse();
        stubProductLookup();
        stubProductResponse();

        cart.getItems().add(cartItem);

        when(cartItemRepository.findByCartAndProduct(cart, product))
                .thenReturn(Optional.of(cartItem));

        when(cartItemRepository.save(any(CartItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.updateQuantity(
                10L,
                new UpdateCartItemRequest(4),
                authentication
        );

        assertEquals(4, cartItem.getQuantity());
        assertEquals(4, response.items().get(0).quantity());
        assertEquals(
                new BigDecimal("200000.00"),
                response.totalAmount()
        );

        verify(cartItemRepository).save(cartItem);
    }

    @Test
    void updateQuantityFailsWhenProductDoesNotExist() {
        stubExistingUserAndCart();

        when(productRepository.findById(10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateQuantity(
                        10L,
                        new UpdateCartItemRequest(3),
                        authentication
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void updateQuantityFailsWhenStockIsInsufficient() {
        stubExistingUserAndCart();
        stubProductLookup();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateQuantity(
                        10L,
                        new UpdateCartItemRequest(11),
                        authentication
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void updateQuantityFailsWhenCartItemDoesNotExist() {
        stubExistingUserAndCart();
        stubProductLookup();

        when(cartItemRepository.findByCartAndProduct(cart, product))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateQuantity(
                        10L,
                        new UpdateCartItemRequest(3),
                        authentication
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    // REMOVE ITEM

    @Test
    void removeItemSuccessfully() {
        stubExistingUserAndCart();
        stubUserResponse();

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        cart.getItems().add(cartItem);

        when(cartItemRepository.findByCartAndProduct(cart, product))
                .thenReturn(Optional.of(cartItem));

        doAnswer(invocation -> {
            cart.getItems().remove(cartItem);
            return null;
        }).when(cartItemRepository).delete(cartItem);

        CartResponse response =
                cartService.removeItem(10L, authentication);

        assertNotNull(response);
        assertTrue(response.items().isEmpty());
        assertEquals(BigDecimal.ZERO, response.totalAmount());

        verify(cartItemRepository).delete(cartItem);
    }

    @Test
    void removeItemFailsWhenProductDoesNotExist() {
        stubExistingUserAndCart();

        when(productRepository.findById(10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.removeItem(10L, authentication)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void removeItemFailsWhenCartItemDoesNotExist() {
        stubExistingUserAndCart();

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        when(cartItemRepository.findByCartAndProduct(cart, product))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.removeItem(10L, authentication)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(cartItemRepository, never()).delete(any());
    }

    // CLEAR CART

    @Test
    void clearCartSuccessfully() {
        stubExistingUserAndCart();

        cart.getItems().add(cartItem);

        cartService.clearCart(authentication);

        assertTrue(cart.getItems().isEmpty());

        verify(cartRepository).save(cart);
    }

    @Test
    void clearCartSuccessfullyWhenCartIsAlreadyEmpty() {
        stubExistingUserAndCart();

        cartService.clearCart(authentication);

        assertTrue(cart.getItems().isEmpty());

        verify(cartRepository).save(cart);
    }

    @Test
    void clearCartCreatesCartWhenCartDoesNotExist() {
        stubUserOnly();

        when(cartRepository.findByUser(user))
                .thenReturn(Optional.empty());

        when(cartRepository.save(any(Cart.class)))
                .thenAnswer(invocation -> {
                    Cart newCart = invocation.getArgument(0);
                    newCart.setId(100L);
                    newCart.setItems(new ArrayList<>());
                    return newCart;
                });

        assertDoesNotThrow(
                () -> cartService.clearCart(authentication)
        );

        verify(cartRepository, times(2)).save(any(Cart.class));
    }
}
