package com.dietitian.models.webhookmodels;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Stores processed Razorpay webhook event IDs so duplicate deliveries do not
 * confirm a booking or trigger the same work twice.
 */
@Entity
@Table(name = "razorpay_webhook_events")
@Getter
@Setter
public class RazorpayWebhookEvent {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String eventId;

    @Column(nullable = false, length = 100)
    private String eventType;

    @Column(nullable = false, updatable = false)
    private LocalDateTime receivedAt = LocalDateTime.now();

    private LocalDateTime processedAt;
}
