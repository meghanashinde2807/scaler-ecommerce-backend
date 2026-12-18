package com.scaler.ecommerce.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

@Service
public class EcommerceMetricsService {

    private final Counter ordersCreated;
    private final Counter successfulPayments;
    private final Counter failedPayments;
    private final Counter refundsProcessed;

    public EcommerceMetricsService(MeterRegistry registry) {

        this.ordersCreated = Counter.builder("ecommerce.orders.created")
                .description("Total orders created")
                .register(registry);

        this.successfulPayments = Counter.builder("ecommerce.payments.success")
                .description("Total successful payments")
                .register(registry);

        this.failedPayments = Counter.builder("ecommerce.payments.failed")
                .description("Total failed payments")
                .register(registry);

        this.refundsProcessed = Counter.builder("ecommerce.refunds.processed")
                .description("Total refunds processed")
                .register(registry);
    }

    public void incrementOrdersCreated() {
        ordersCreated.increment();
    }

    public void incrementSuccessfulPayments() {
        successfulPayments.increment();
    }

    public void incrementFailedPayments() {
        failedPayments.increment();
    }

    public void incrementRefundsProcessed() {
        refundsProcessed.increment();
    }
}