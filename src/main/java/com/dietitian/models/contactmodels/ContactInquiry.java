package com.dietitian.models.contactmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "contact_inquiries", indexes = {
        @Index(name = "idx_contact_inquiry_created", columnList = "createdAt DESC"),
        @Index(name = "idx_contact_inquiry_status", columnList = "status")
})
@Getter
@Setter
public class ContactInquiry {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 50)
    private String phone;

    @Column(length = 150)
    private String email;

    @Column(length = 150)
    private String concern;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false, length = 30)
    private String status = "NEW"; // NEW, CONTACTED, CONVERTED, CLOSED

    @Column(name = "whatsapp_alert_sent")
    private Boolean whatsappAlertSent = false;

    @Column(name = "email_alert_sent")
    private Boolean emailAlertSent = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
