package com.dietitian.models.bookingmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * A public consultation booking - created BEFORE someone is a Client.
 * This is intentionally separate from the `clients` table: most people who
 * book a paid consultation never convert into an enrolled client. Once
 * Ruchika decides to onboard someone after the call, a Client row gets
 * created (client_id below links to it, nullable until that happens).
 */
@Entity
@Table(
        name = "consultation_bookings",
        indexes = {
                @Index(name = "idx_booking_date_slot_status", columnList = "booking_date, slot_start_time, status"),
                @Index(name = "idx_booking_status_created_at", columnList = "status, created_at"),
                @Index(name = "idx_booking_status_confirmed_at", columnList = "status, confirmed_at")
        }
)
@Getter
@Setter
public class ConsultationBooking {

    @Id
    @GeneratedValue
    private UUID id;

    // ===== Intake form fields =====
    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Integer age;

    @Column(nullable = false)
    private String gender;

    @Column(nullable = false)
    private Double weightKg;

    @Column(nullable = false)
    private Double heightCm;

    @Column(nullable = false, length = 500)
    private String goal;

    @Column(nullable = false)
    private String phone;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private String dietType;

    @Column(length = 500)
    private String medication;

    @Column(nullable = false)
    private LocalDate bookingDate;

    @Column(nullable = false)
    private LocalTime slotStartTime; // hourly slot, e.g. 09:00 means the 9AM-10AM slot

    // ===== Payment =====
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status = BookingStatus.PENDING;

    @Column(nullable = false)
    private Integer amountPaidInr;

    @Column(nullable = false)
    private Boolean consultationFeeAdjustable = true;

    @Column(unique = true)
    private String razorpayOrderId;

    private String razorpayPaymentId;

    // ===== Meeting =====
    private String meetingLink;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, columnDefinition = "varchar(30) default 'NOT_STARTED'")
    private MeetingStatus meetingStatus = MeetingStatus.NOT_STARTED;

    private LocalDateTime meetingCompletedAt;

    // ===== Client Workspace (Google Drive & Notes) =====
    @Column(length = 1000)
    private String driveFolderUrl;

    @Column(columnDefinition = "TEXT")
    private String clinicalNotes;

    // ===== Conversion tracking =====
    // Set once Ruchika converts this lead into a real Client after the call.
    private UUID convertedClientId;

    // ===== Email delivery tracking =====
    // These flags make confirmation emails retryable if SMTP is temporarily unavailable.
    // Existing rows are treated as already processed when the columns are added.
    @Column(nullable = false, columnDefinition = "boolean default true")
    private Boolean clientEmailSent = false;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private Boolean adminEmailSent = false;

    private LocalDateTime clientEmailSentAt;
    private LocalDateTime adminEmailSentAt;

    // ===== Timestamps =====
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime confirmedAt;

    @Column(nullable = false)
    private Boolean viewed = false;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private Boolean whatsappReminderSent = false;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private Boolean whatsappConfirmationSent = false;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private Boolean disabled = false;
}
