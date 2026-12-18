package com.scaler.ecommerce.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record RefundRequest(

        @NotNull(message = "Payment ID is required")
        @Positive(message = "Payment ID must be positive")
        Long paymentId,

        @NotNull(message = "Refund amount is required")
        @DecimalMin(
                value = "0.01",
                message = "Refund amount must be greater than zero"
        )
        BigDecimal amount

) {
}