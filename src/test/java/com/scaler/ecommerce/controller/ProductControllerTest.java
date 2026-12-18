
package com.scaler.ecommerce.controller;

import com.scaler.ecommerce.dto.ProductRequest;
import com.scaler.ecommerce.dto.ProductResponse;
import com.scaler.ecommerce.service.ProductService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductControllerTest {

    @Mock
    private ProductService productService;

    @Mock
    private ProductRequest productRequest;

    @Mock
    private ProductResponse productResponse;

    @InjectMocks
    private ProductController productController;

    @Test
    void createProductSuccessfully() {

        when(productService.createProduct(productRequest))
                .thenReturn(productResponse);

        ResponseEntity<ProductResponse> response =
                productController.createProduct(productRequest);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertSame(productResponse, response.getBody());

        verify(productService).createProduct(productRequest);
    }

    @Test
    void createProductPropagatesServiceException() {

        when(productService.createProduct(productRequest))
                .thenThrow(new RuntimeException("Product creation failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> productController.createProduct(productRequest)
        );

        assertEquals("Product creation failed", exception.getMessage());

        verify(productService).createProduct(productRequest);
    }

    @Test
    void getAllProductsSuccessfully() {

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.ASC, "id")
        );

        Page<ProductResponse> productPage =
                new PageImpl<>(List.of(productResponse), pageable, 1);

        when(productService.getProducts(
                null,
                null,
                null,
                null,
                pageable
        )).thenReturn(productPage);

        ResponseEntity<Page<ProductResponse>> response =
                productController.getAllProducts(
                        0,
                        10,
                        "id",
                        "asc",
                        null,
                        null,
                        null,
                        null
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(productPage, response.getBody());

        verify(productService).getProducts(
                null,
                null,
                null,
                null,
                pageable
        );
    }

    @Test
    void getAllProductsWithSearchAndFiltersSuccessfully() {

        String search = "Laptop";
        Long categoryId = 1L;
        BigDecimal minPrice = new BigDecimal("1000");
        BigDecimal maxPrice = new BigDecimal("5000");

        Pageable pageable = PageRequest.of(
                0,
                5,
                Sort.by(Sort.Direction.DESC, "price")
        );

        Page<ProductResponse> productPage =
                new PageImpl<>(List.of(productResponse), pageable, 1);

        when(productService.getProducts(
                search,
                categoryId,
                minPrice,
                maxPrice,
                pageable
        )).thenReturn(productPage);

        ResponseEntity<Page<ProductResponse>> response =
                productController.getAllProducts(
                        0,
                        5,
                        "price",
                        "desc",
                        search,
                        categoryId,
                        minPrice,
                        maxPrice
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(productPage, response.getBody());

        verify(productService).getProducts(
                search,
                categoryId,
                minPrice,
                maxPrice,
                pageable
        );
    }

    @Test
    void getAllProductsFailsWhenPageNumberIsNegative() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productController.getAllProducts(
                        -1,
                        10,
                        "id",
                        "asc",
                        null,
                        null,
                        null,
                        null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(productService);
    }

    @Test
    void getAllProductsFailsWhenPageSizeIsLessThanOne() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productController.getAllProducts(
                        0,
                        0,
                        "id",
                        "asc",
                        null,
                        null,
                        null,
                        null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(productService);
    }

    @Test
    void getAllProductsFailsWhenPageSizeExceedsOneHundred() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productController.getAllProducts(
                        0,
                        101,
                        "id",
                        "asc",
                        null,
                        null,
                        null,
                        null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(productService);
    }

    @Test
    void getAllProductsFailsWhenSortFieldIsInvalid() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productController.getAllProducts(
                        0,
                        10,
                        "invalidField",
                        "asc",
                        null,
                        null,
                        null,
                        null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(productService);
    }

    @Test
    void getAllProductsFailsWhenSortDirectionIsInvalid() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productController.getAllProducts(
                        0,
                        10,
                        "id",
                        "invalid",
                        null,
                        null,
                        null,
                        null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(productService);
    }

    @Test
    void getProductByIdSuccessfully() {

        Long productId = 1L;

        when(productService.getProductById(productId))
                .thenReturn(productResponse);

        ResponseEntity<ProductResponse> response =
                productController.getProductById(productId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(productResponse, response.getBody());

        verify(productService).getProductById(productId);
    }

    @Test
    void getProductByIdPropagatesServiceException() {

        Long productId = 999L;

        when(productService.getProductById(productId))
                .thenThrow(new RuntimeException("Product not found"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> productController.getProductById(productId)
        );

        assertEquals("Product not found", exception.getMessage());

        verify(productService).getProductById(productId);
    }

    @Test
    void updateProductSuccessfully() {

        Long productId = 1L;

        when(productService.updateProduct(productId, productRequest))
                .thenReturn(productResponse);

        ResponseEntity<ProductResponse> response =
                productController.updateProduct(
                        productId,
                        productRequest
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(productResponse, response.getBody());

        verify(productService).updateProduct(productId, productRequest);
    }

    @Test
    void updateProductPropagatesServiceException() {

        Long productId = 999L;

        when(productService.updateProduct(productId, productRequest))
                .thenThrow(new RuntimeException("Product update failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> productController.updateProduct(
                        productId,
                        productRequest
                )
        );

        assertEquals("Product update failed", exception.getMessage());

        verify(productService).updateProduct(productId, productRequest);
    }

    @Test
    void deleteProductSuccessfully() {

        Long productId = 1L;

        doNothing().when(productService).deleteProduct(productId);

        ResponseEntity<Void> response =
                productController.deleteProduct(productId);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        verify(productService).deleteProduct(productId);
    }

    @Test
    void deleteProductPropagatesServiceException() {

        Long productId = 999L;

        doThrow(new RuntimeException("Product deletion failed"))
                .when(productService)
                .deleteProduct(productId);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> productController.deleteProduct(productId)
        );

        assertEquals("Product deletion failed", exception.getMessage());

        verify(productService).deleteProduct(productId);
    }
}
