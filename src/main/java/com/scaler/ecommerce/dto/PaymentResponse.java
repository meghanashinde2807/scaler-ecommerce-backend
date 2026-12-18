
package com.scaler.ecommerce.dto;

import com.scaler.ecommerce.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long paymentId,
        Long orderId,
        BigDecimal amount,
        String paymentMethod,
        PaymentStatus status,
        LocalDateTime paymentDate
) {
}
