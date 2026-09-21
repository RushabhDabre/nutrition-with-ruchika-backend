package com.dietitian.repository.webhookrepository;

import com.dietitian.models.webhookmodels.RazorpayWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RazorpayWebhookEventRepository extends JpaRepository<RazorpayWebhookEvent, UUID> {
    Optional<RazorpayWebhookEvent> findByEventId(String eventId);
}
