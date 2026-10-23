package com.dietitian.repository.bookingrepository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.dietitian.models.bookingmodels.BookingStatus;
import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.bookingmodels.MeetingStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsultationBookingRepository extends JpaRepository<ConsultationBooking, UUID> {
    Optional<ConsultationBooking> findByRazorpayOrderId(String orderId);

    List<ConsultationBooking> findByStatusOrderByConfirmedAtDesc(BookingStatus status);

    @Query("SELECT b FROM ConsultationBooking b WHERE b.bookingDate = :date " +
            "AND b.slotStartTime >= :startTime AND b.slotStartTime <= :endTime " +
            "AND b.status = 'CONFIRMED' AND (b.whatsappReminderSent = false OR b.whatsappReminderSent IS NULL)")
    List<ConsultationBooking> findUpcomingUnreminded(@Param("date") LocalDate date, 
                                                     @Param("startTime") LocalTime startTime, 
                                                     @Param("endTime") LocalTime endTime);

    @Query("SELECT b FROM ConsultationBooking b WHERE b.bookingDate = :date " +
            "AND (b.status = 'CONFIRMED' OR (b.status = 'PENDING' AND b.createdAt > :pendingCutoff)) " +
            "AND (b.disabled = false OR b.disabled IS NULL)")
    List<ConsultationBooking> findActiveBookingsForDate(@Param("date") LocalDate date,
                                                        @Param("pendingCutoff") LocalDateTime pendingCutoff);

    @Query("SELECT b FROM ConsultationBooking b WHERE b.bookingDate = :date AND b.slotStartTime = :time " +
            "AND (b.status = 'CONFIRMED' OR (b.status = 'PENDING' AND b.createdAt > :pendingCutoff)) " +
            "AND (b.disabled = false OR b.disabled IS NULL)")
    List<ConsultationBooking> findActiveBookingsForSlot(@Param("date") LocalDate date,
                                                        @Param("time") LocalTime time,
                                                        @Param("pendingCutoff") LocalDateTime pendingCutoff);

    @Query("SELECT b FROM ConsultationBooking b WHERE b.bookingDate BETWEEN :startDate AND :endDate " +
            "AND (b.status = 'CONFIRMED' OR (b.status = 'PENDING' AND b.createdAt > :pendingCutoff)) " +
            "AND (b.disabled = false OR b.disabled IS NULL)")
    List<ConsultationBooking> findActiveBookingsForDateRange(@Param("startDate") LocalDate startDate,
                                                              @Param("endDate") LocalDate endDate,
                                                              @Param("pendingCutoff") LocalDateTime pendingCutoff);

    /**
     * PostgreSQL transaction-scoped advisory lock used to serialize creation
     * of a pending reservation for one exact date/time slot. This lock is
     * held only for the short DB transaction; Razorpay calls happen after
     * that transaction commits.
     */
    @Query(value = "SELECT pg_advisory_xact_lock(CAST(hashtext(:lockKey) AS bigint))", nativeQuery = true)
    void acquireSlotLock(@Param("lockKey") String lockKey);

    long countByStatusAndViewedFalse(BookingStatus status);

    List<ConsultationBooking> findTop100ByStatusAndRazorpayOrderIdIsNullAndCreatedAtBeforeOrderByCreatedAtAsc(
            BookingStatus status, LocalDateTime cutoff);
    
    @Query("SELECT b FROM ConsultationBooking b WHERE b.status = 'CONFIRMED' " +
            "AND (b.clientEmailSent = false OR b.clientEmailSent IS NULL " +
            "OR b.adminEmailSent = false OR b.adminEmailSent IS NULL " +
            "OR b.whatsappConfirmationSent = false OR b.whatsappConfirmationSent IS NULL) " +
            "ORDER BY b.confirmedAt ASC")
    List<ConsultationBooking> findBookingsNeedingEmailRetry(org.springframework.data.domain.Pageable pageable);

        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query("UPDATE ConsultationBooking b SET b.status = :confirmedStatus, " +
                "b.razorpayPaymentId = :paymentId, " +
                "b.meetingLink = :meetingLink, " +
                "b.meetingStatus = :meetingStatus, " +
                "b.confirmedAt = :confirmedAt " +
                "WHERE b.razorpayOrderId = :orderId AND b.status = :pendingStatus")
        int confirmPaymentIfPending(
                @Param("orderId") String orderId,
                @Param("paymentId") String paymentId,
                @Param("meetingLink") String meetingLink,
                @Param("meetingStatus") MeetingStatus meetingStatus,
                @Param("confirmedAt") LocalDateTime confirmedAt,
                @Param("pendingStatus") BookingStatus pendingStatus,
                @Param("confirmedStatus") BookingStatus confirmedStatus);

        @Modifying(flushAutomatically = true)
        @Query("UPDATE ConsultationBooking b SET b.clientEmailSent = true, " +
                "b.clientEmailSentAt = :sentAt " +
                "WHERE b.id = :id AND " +
                "(b.clientEmailSent = false OR b.clientEmailSent IS NULL)")
        int markClientEmailSentIfPending(
                @Param("id") UUID id,
                @Param("sentAt") LocalDateTime sentAt);
        
        @Modifying (flushAutomatically = true)
        @Query("UPDATE ConsultationBooking b SET b.adminEmailSent = true, " +
                "b.adminEmailSentAt = :sentAt " +
                "WHERE b.id = :id AND " +
                "(b.adminEmailSent = false OR b.adminEmailSent IS NULL)")
        int markAdminEmailSentIfPending(
                @Param("id") UUID id,
                @Param("sentAt") LocalDateTime sentAt);
}
