package com.dietitian.booking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsultationBookingRepository extends JpaRepository<ConsultationBooking, UUID> {
    Optional<ConsultationBooking> findByRazorpayOrderId(String razorpayOrderId);
    List<ConsultationBooking> findByStatusOrderByConfirmedAtDesc(BookingStatus status);
}
