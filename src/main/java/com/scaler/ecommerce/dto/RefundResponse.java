package com.scaler.ecommerce.dto;

import com.scaler.ecommerce.entity.RefundStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RefundResponse(

        Long refundId,

        Long paymentId,

        BigDecimal refundAmount,

        String stripeRefundId,

        RefundStatus status,

        LocalDateTime createdAt

) {
}