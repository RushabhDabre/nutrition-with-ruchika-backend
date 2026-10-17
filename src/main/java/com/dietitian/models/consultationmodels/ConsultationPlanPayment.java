package com.dietitian.models.consultationmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "consultation_plan_payments",
        indexes = {
                @Index(name = "idx_plan_payment_booking", columnList = "booking_id"),
                @Index(name = "idx_plan_payment_status", columnList = "status"),
                @Index(name = "idx_plan_payment_reconcile", columnList = "status, last_reconciled_at")
        }
)
@Getter
@Setter
public class ConsultationPlanPayment {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "booking_plan_key", nullable = false, unique = true, length = 100)
    private String bookingPlanKey;

    @Column(nullable = false, length = 100)
    private String planNameSnapshot;

    @Column(nullable = false)
    private Integer amountInr;

    @Column(unique = true, length = 100)
    private String razorpayPaymentLinkId;

    @Column(length = 500)
    private String razorpayShortUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentLinkStatus status = PaymentLinkStatus.CREATING;

    @Column(length = 100)
    private String razorpayPaymentId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime paidAt;

    private LocalDateTime expiresAt;

    private LocalDateTime lastReconciledAt;

    @Column(name = "whatsapp_payment_link_sent")
    private Boolean whatsappPaymentLinkSent = false;

    @Column(name = "whatsapp_receipt_sent")
    private Boolean whatsappReceiptSent = false;
}
