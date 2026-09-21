package com.dietitian.repository.bookingrepository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.dietitian.models.bookingmodels.BookingStatus;
import com.dietitian.models.bookingmodels.ConsultationBooking;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsultationBookingRepository extends JpaRepository<ConsultationBooking, UUID> {
    Optional<ConsultationBooking> findByRazorpayOrderId(String razorpayOrderId);
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM ConsultationBooking b WHERE b.razorpayOrderId = :orderId")
    Optional<ConsultationBooking> findByRazorpayOrderIdForUpdate( @Param("orderId") String orderId);
    
    List<ConsultationBooking> findByStatusOrderByConfirmedAtDesc(BookingStatus status);

    @Query("SELECT b FROM ConsultationBooking b WHERE b.bookingDate = :date " +
            "AND (b.status = 'CONFIRMED' OR (b.status = 'PENDING' AND b.createdAt > :pendingCutoff))")
    List<ConsultationBooking> findActiveBookingsForDate(@Param("date") LocalDate date,
                                                        @Param("pendingCutoff") LocalDateTime pendingCutoff);

    @Query("SELECT b FROM ConsultationBooking b WHERE b.bookingDate = :date AND b.slotStartTime = :time " +
            "AND (b.status = 'CONFIRMED' OR (b.status = 'PENDING' AND b.createdAt > :pendingCutoff))")
    List<ConsultationBooking> findActiveBookingsForSlot(@Param("date") LocalDate date,
                                                        @Param("time") LocalTime time,
                                                        @Param("pendingCutoff") LocalDateTime pendingCutoff);

    long countByStatusAndViewedFalse(BookingStatus status);
    
    @Query("SELECT b FROM ConsultationBooking b WHERE b.status = 'CONFIRMED' " +
            "AND (b.clientEmailSent = false OR b.clientEmailSent IS NULL " +
            "OR b.adminEmailSent = false OR b.adminEmailSent IS NULL) " +
            "ORDER BY b.confirmedAt ASC")
    List<ConsultationBooking> findBookingsNeedingEmailRetry(org.springframework.data.domain.Pageable pageable);

}
