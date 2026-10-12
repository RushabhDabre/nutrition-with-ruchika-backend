package com.dietitian.models.consultationmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "program_purchases",
        indexes = {
                @Index(name = "idx_program_purchase_order_id", columnList = "razorpay_order_id"),
                @Index(name = "idx_program_purchase_status", columnList = "status")
        }
)
@Getter
@Setter
public class ProgramPurchase {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "plan_id")
    private ConsultationPlan plan;

    @Column(nullable = false, length = 150)
    private String planName;

    @Column(nullable = false)
    private Integer amountPaidInr;

    @Column(nullable = false, length = 100)
    private String clientName;

    @Column(nullable = false, length = 20)
    private String clientPhone;

    @Column(nullable = false, length = 120)
    private String clientEmail;

    @Column(length = 100)
    private String clientCity;

    @Column(length = 500)
    private String notes;

    @Column(name = "razorpay_order_id", unique = true, length = 100)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", length = 100)
    private String razorpayPaymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProgramPurchaseStatus status = ProgramPurchaseStatus.PENDING;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime paidAt;

    public enum ProgramPurchaseStatus {
        PENDING,
        PAID,
        CANCELLED
    }
}
