
package com.scaler.ecommerce.repository;

import com.scaler.ecommerce.entity.Product;
import com.scaler.ecommerce.entity.Review;
import com.scaler.ecommerce.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByProductOrderByCreatedAtDesc(Product product);

    Optional<Review> findByIdAndUser(Long id, User user);

    boolean existsByUserAndProduct(User user, Product product);
}
