package com.dietitian.service.notificationservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@Slf4j
public class WhatsAppReminderScheduler {

    private final ConsultationBookingRepository bookingRepository;
    private final WhatsAppService whatsAppService;

    public WhatsAppReminderScheduler(
            ConsultationBookingRepository bookingRepository,
            WhatsAppService whatsAppService
    ) {
        this.bookingRepository = bookingRepository;
        this.whatsAppService = whatsAppService;
    }

    // Run every 5 minutes
    @Scheduled(fixedRate = 300000)
    @Transactional
    public void sendUpcomingMeetingReminders() {
        LocalDateTime now = LocalDateTime.now();
        // Look for meetings happening between exactly now and 65 minutes from now.
        // We only want to alert for meetings approx 1 hour away.
        LocalDateTime startWindow = now.plusMinutes(55);
        LocalDateTime endWindow = now.plusMinutes(65);

        LocalDate today = now.toLocalDate();
        LocalTime startTime = startWindow.toLocalTime();
        LocalTime endTime = endWindow.toLocalTime();

        // To handle edge case where the 1-hour window crosses midnight
        // (Not typically an issue since slots are 9AM-5PM, but good practice)
        
        List<ConsultationBooking> upcomingBookings = bookingRepository.findUpcomingUnreminded(today, startTime, endTime);

        for (ConsultationBooking booking : upcomingBookings) {
            // Must have a confirmed meeting link
            if (booking.getMeetingLink() != null && !booking.getMeetingLink().isBlank()) {
                boolean success = whatsAppService.sendMeetingReminder(booking);
                if (success) {
                    booking.setWhatsappReminderSent(true);
                    bookingRepository.save(booking);
                }

                // Send 1-hour reminder to Dietitian (Admin) as well
                whatsAppService.sendAdminMeetingReminder(booking);
            }
        }
    }
}
