
package com.scaler.ecommerce.repository;

import com.scaler.ecommerce.entity.Cart;
import com.scaler.ecommerce.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUser(User user);
}
