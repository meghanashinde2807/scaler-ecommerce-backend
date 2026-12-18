
package com.scaler.ecommerce.repository;

import com.scaler.ecommerce.entity.Refund;
import com.scaler.ecommerce.entity.RefundStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    Optional<Refund> findByIdempotencyKey(String idempotencyKey);

    Optional<Refund> findByStripeRefundId(String stripeRefundId);

    List<Refund> findByPayment_Id(Long paymentId);

    List<Refund> findByPayment_IdAndStatus(
            Long paymentId,
            RefundStatus status
    );

    boolean existsByIdempotencyKey(String idempotencyKey);

    @Query("""
        SELECT COALESCE(SUM(r.amount), 0)
        FROM Refund r
        WHERE r.payment.id = :paymentId
        AND r.status IN (
            com.scaler.ecommerce.entity.RefundStatus.PENDING,
            com.scaler.ecommerce.entity.RefundStatus.SUCCEEDED
        )
    """)
    BigDecimal getTotalRefundedOrPendingAmount(
            @Param("paymentId") Long paymentId
    );
}
