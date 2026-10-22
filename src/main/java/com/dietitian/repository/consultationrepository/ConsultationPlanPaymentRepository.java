package com.dietitian.repository.consultationrepository;

import com.dietitian.models.consultationmodels.ConsultationPlanPayment;
import com.dietitian.models.consultationmodels.PaymentLinkStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsultationPlanPaymentRepository extends JpaRepository<ConsultationPlanPayment, UUID> {
    List<ConsultationPlanPayment> findAllByOrderByCreatedAtDesc();

    Optional<ConsultationPlanPayment> findByBookingPlanKey(String bookingPlanKey);

    List<ConsultationPlanPayment> findByBookingIdOrderByCreatedAtDesc(UUID bookingId);

    Optional<ConsultationPlanPayment> findByRazorpayPaymentLinkId(String razorpayPaymentLinkId);

    List<ConsultationPlanPayment> findByStatusAndRazorpayPaymentLinkIdIsNotNullAndLastReconciledAtBeforeOrderByCreatedAtAsc(
            PaymentLinkStatus status, LocalDateTime cutoff, Pageable pageable);

    List<ConsultationPlanPayment> findByStatusAndRazorpayPaymentLinkIdIsNotNullAndLastReconciledAtIsNullOrderByCreatedAtAsc(
            PaymentLinkStatus status, Pageable pageable);

    List<ConsultationPlanPayment> findByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
            PaymentLinkStatus status, LocalDateTime cutoff, Pageable pageable);
}
