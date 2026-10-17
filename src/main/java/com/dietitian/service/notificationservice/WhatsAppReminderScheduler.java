package com.dietitian.service.notificationservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

@Service
@Slf4j
public class WhatsAppReminderScheduler {

    private final ConsultationBookingRepository bookingRepository;
    private final WhatsAppService whatsAppService;

    @Value("${app.time-zone:${app.calendar.time-zone:Asia/Kolkata}}")
    private String appTimeZone;

    public WhatsAppReminderScheduler(
            ConsultationBookingRepository bookingRepository,
            WhatsAppService whatsAppService
    ) {
        this.bookingRepository = bookingRepository;
        this.whatsAppService = whatsAppService;
    }

    // Run every 60 seconds (1 minute) to ensure last-minute bookings (< 1 hour) receive reminders promptly
    @Scheduled(fixedRateString = "${whatsapp.reminder.interval-ms:60000}")
    @Transactional
    public void sendUpcomingMeetingReminders() {
        ZonedDateTime now = ZonedDateTime.now(ZoneId.of(appTimeZone != null && !appTimeZone.isBlank() ? appTimeZone : "Asia/Kolkata"));
        LocalDate today = now.toLocalDate();

        // Check for any confirmed meeting starting between now (with 2-min grace period) and 65 minutes ahead
        LocalTime startTime = now.toLocalTime().minusMinutes(2);
        LocalTime endTime;

        if (now.plusMinutes(65).toLocalDate().isAfter(today)) {
            // If the 65-minute window crosses midnight, cap at end of day
            endTime = LocalTime.MAX;
        } else {
            endTime = now.plusMinutes(65).toLocalTime();
        }

        // If subtracting 2 minutes crossed before midnight, cap at start of day
        if (now.minusMinutes(2).toLocalDate().isBefore(today)) {
            startTime = LocalTime.MIN;
        }

        List<ConsultationBooking> upcomingBookings = bookingRepository.findUpcomingUnreminded(today, startTime, endTime);

        for (ConsultationBooking booking : upcomingBookings) {
            // Must have a confirmed meeting link
            if (booking.getMeetingLink() != null && !booking.getMeetingLink().isBlank()) {
                log.info("Sending upcoming meeting reminder for bookingId={} slotStartTime={} clientPhone={}",
                        booking.getId(), booking.getSlotStartTime(), booking.getPhone());

                boolean success = whatsAppService.sendMeetingReminder(booking);
                if (success) {
                    booking.setWhatsappReminderSent(true);
                    bookingRepository.save(booking);
                    log.info("Meeting reminder marked as sent for bookingId={}", booking.getId());
                } else {
                    log.warn("Meeting reminder failed to send for bookingId={}, will retry on next cycle", booking.getId());
                }

                // Send 1-hour reminder to Dietitian (Admin) as well
                whatsAppService.sendAdminMeetingReminder(booking);
            }
        }
    }
}
