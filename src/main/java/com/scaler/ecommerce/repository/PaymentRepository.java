
package com.scaler.ecommerce.repository;

import com.scaler.ecommerce.entity.Payment;
import com.scaler.ecommerce.entity.PaymentStatus;
import com.scaler.ecommerce.entity.User;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByStripeSessionId(String stripeSessionId);

    List<Payment> findByOrder_User(User user);

    // Retrieve every payment attempt associated with an order
    List<Payment> findByOrder_Id(Long orderId);

    List<Payment> findByPaymentMethodAndStatus(
            String paymentMethod,
            PaymentStatus status
    );

    boolean existsByIdempotencyKey(String idempotencyKey);

    boolean existsByStripeSessionId(String stripeSessionId);

    // Lock payment row while processing a refund
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.id = :paymentId")
    Optional<Payment> findByIdForUpdate(
            @Param("paymentId") Long paymentId
    );
}
