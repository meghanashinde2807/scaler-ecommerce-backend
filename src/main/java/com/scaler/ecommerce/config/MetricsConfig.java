package com.scaler.ecommerce.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MetricsConfig {

    @Bean
    public String applicationMetric(MeterRegistry meterRegistry) {

        meterRegistry.gauge(
                "ecommerce.application.status",
                1
        );

        return "Ecommerce metrics initialized";
    }
}