
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.ProductRequest;
import com.scaler.ecommerce.dto.ProductResponse;
import com.scaler.ecommerce.entity.Category;
import com.scaler.ecommerce.entity.Product;
import com.scaler.ecommerce.repository.CategoryRepository;
import com.scaler.ecommerce.repository.ProductRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private ProductService productService;

    private Category category;
    private Product product;
    private ProductRequest productRequest;

    @BeforeEach
    void setUp() {
        category = new Category();
        category.setId(1L);
        category.setName("Electronics");

        product = new Product();
        product.setId(10L);
        product.setName("Laptop");
        product.setDescription("Gaming laptop");
        product.setPrice(new BigDecimal("50000.00"));
        product.setStockQuantity(20);
        product.setCategory(category);

        productRequest = new ProductRequest(
                "Laptop",
                "Gaming laptop",
                new BigDecimal("50000.00"),
                20,
                1L
        );
    }

    @Test
    void createProductSuccessfully() {
        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> {
                    Product saved = invocation.getArgument(0);
                    saved.setId(10L);
                    return saved;
                });

        ProductResponse response =
                productService.createProduct(productRequest);

        assertNotNull(response);
        assertEquals(10L, response.id());
        assertEquals("Laptop", response.name());
        assertEquals("Gaming laptop", response.description());
        assertEquals(new BigDecimal("50000.00"), response.price());
        assertEquals(20, response.stockQuantity());
        assertEquals(1L, response.categoryId());
        assertEquals("Electronics", response.categoryName());

        verify(categoryRepository).findById(1L);
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void createProductFailsWhenCategoryDoesNotExist() {
        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        ProductRequest request = new ProductRequest(
                "Laptop",
                "Gaming laptop",
                new BigDecimal("50000.00"),
                20,
                99L
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productService.createProduct(request)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertTrue(exception.getReason().contains("Category not found"));

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void getAllProductsSuccessfully() {
        when(productRepository.findAll())
                .thenReturn(List.of(product));

        List<ProductResponse> responses =
                productService.getAllProducts();

        assertEquals(1, responses.size());
        assertEquals("Laptop", responses.get(0).name());
        assertEquals("Electronics", responses.get(0).categoryName());

        verify(productRepository).findAll();
    }

    @Test
    void getProductsWithPaginationSuccessfully() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> productPage =
                new PageImpl<>(List.of(product), pageable, 1);

        when(productRepository.findAll(
                any(org.springframework.data.jpa.domain.Specification.class),
                eq(pageable)
        )).thenReturn(productPage);

        Page<ProductResponse> response = productService.getProducts(
                null,
                null,
                null,
                null,
                pageable
        );

        assertEquals(1, response.getTotalElements());
        assertEquals("Laptop", response.getContent().get(0).name());

        verify(productRepository).findAll(
                any(org.springframework.data.jpa.domain.Specification.class),
                eq(pageable)
        );
    }

    @Test
    void getProductsWithSearchAndFiltersSuccessfully() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> productPage =
                new PageImpl<>(List.of(product), pageable, 1);

        when(productRepository.findAll(
                any(org.springframework.data.jpa.domain.Specification.class),
                eq(pageable)
        )).thenReturn(productPage);

        Page<ProductResponse> response = productService.getProducts(
                "Laptop",
                1L,
                new BigDecimal("10000.00"),
                new BigDecimal("60000.00"),
                pageable
        );

        assertEquals(1, response.getTotalElements());
        assertEquals("Laptop", response.getContent().get(0).name());

        verify(productRepository).findAll(
                any(org.springframework.data.jpa.domain.Specification.class),
                eq(pageable)
        );
    }

    @Test
    void getProductsFailsWhenMinimumPriceIsGreaterThanMaximumPrice() {
        Pageable pageable = PageRequest.of(0, 10);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productService.getProducts(
                        null,
                        null,
                        new BigDecimal("60000.00"),
                        new BigDecimal("10000.00"),
                        pageable
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(
                "Minimum price cannot be greater than maximum price",
                exception.getReason()
        );

        verify(productRepository, never()).findAll(
                any(org.springframework.data.jpa.domain.Specification.class),
                any(Pageable.class)
        );
    }

    @Test
    void getProductByIdSuccessfully() {
        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        ProductResponse response =
                productService.getProductById(10L);

        assertNotNull(response);
        assertEquals(10L, response.id());
        assertEquals("Laptop", response.name());
        assertEquals("Electronics", response.categoryName());

        verify(productRepository).findById(10L);
    }

    @Test
    void getProductByIdFailsWhenProductDoesNotExist() {
        when(productRepository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productService.getProductById(99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertTrue(exception.getReason().contains("Product not found"));

        verify(productRepository).findById(99L);
    }

    @Test
    void updateProductSuccessfully() {
        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProductRequest updatedRequest = new ProductRequest(
                "Updated Laptop",
                "Updated gaming laptop",
                new BigDecimal("65000.00"),
                15,
                1L
        );

        ProductResponse response =
                productService.updateProduct(10L, updatedRequest);

        assertEquals("Updated Laptop", response.name());
        assertEquals("Updated gaming laptop", response.description());
        assertEquals(new BigDecimal("65000.00"), response.price());
        assertEquals(15, response.stockQuantity());

        verify(productRepository).findById(10L);
        verify(categoryRepository).findById(1L);
        verify(productRepository).save(product);
    }

    @Test
    void updateProductFailsWhenProductDoesNotExist() {
        when(productRepository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productService.updateProduct(99L, productRequest)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void deleteProductSuccessfully() {
        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        productService.deleteProduct(10L);

        verify(productRepository).findById(10L);
        verify(productRepository).delete(product);
    }

    @Test
    void deleteProductFailsWhenProductDoesNotExist() {
        when(productRepository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productService.deleteProduct(99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(productRepository, never()).delete(any(Product.class));
    }
}
