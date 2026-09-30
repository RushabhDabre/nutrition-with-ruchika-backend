package com.dietitian.service.bookingservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Re-attempts confirmation emails that were not successfully delivered.
 * This protects webhook recovery from temporary SMTP outages.
 */
@Component
public class BookingEmailRetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(BookingEmailRetryScheduler.class);

    private final ConsultationBookingRepository repository;
    private final BookingService bookingService;

    public BookingEmailRetryScheduler(
            ConsultationBookingRepository repository,
            BookingService bookingService) {
        this.repository = repository;
        this.bookingService = bookingService;
    }

    @Scheduled(fixedDelayString = "${app.email-retry-delay-ms:60000}")
    public void retryPendingConfirmationEmails() {
        List<ConsultationBooking> bookings = repository.findBookingsNeedingEmailRetry(PageRequest.of(0, 20));
        for (ConsultationBooking booking : bookings) {
            try {
                bookingService.dispatchPendingConfirmationEmails(booking);
            } catch (Exception ex) {
                log.error("Failed email retry bookingId={}", booking.getId(), ex);
            }
        }
    }
}
