
package com.scaler.ecommerce.repository;

import com.scaler.ecommerce.entity.StripeWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StripeWebhookEventRepository
        extends JpaRepository<StripeWebhookEvent, Long> {

    boolean existsByEventId(String eventId);
}
