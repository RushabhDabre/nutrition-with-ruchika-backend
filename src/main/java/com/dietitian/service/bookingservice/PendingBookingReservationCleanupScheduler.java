package com.dietitian.service.bookingservice;

import com.dietitian.models.bookingmodels.BookingStatus;
import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class PendingBookingReservationCleanupScheduler {

    private final ConsultationBookingRepository repository;
    private final TransactionTemplate transactionTemplate;

    @Value("${app.pending-booking-cleanup-minutes:30}")
    private int cleanupAfterMinutes;

    public PendingBookingReservationCleanupScheduler(
            ConsultationBookingRepository repository,
            @NonNull PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Scheduled(fixedDelayString = "${app.pending-booking-cleanup-delay-ms:900000}")
    public void cancelStaleReservationsWithoutOrder() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(cleanupAfterMinutes);
        List<ConsultationBooking> stale = repository
                .findTop100ByStatusAndRazorpayOrderIdIsNullAndCreatedAtBeforeOrderByCreatedAtAsc(
                        BookingStatus.PENDING, cutoff);

        for (ConsultationBooking booking : stale) {
            transactionTemplate.executeWithoutResult(status ->
                    repository.findById(booking.getId()).ifPresent(current -> {
                        if (current.getStatus() == BookingStatus.PENDING
                                && current.getRazorpayOrderId() == null
                                && current.getCreatedAt() != null
                                && current.getCreatedAt().isBefore(cutoff)) {
                            current.setStatus(BookingStatus.CANCELLED);
                            repository.save(current);
                        }
                    }));
        }
    }
}
