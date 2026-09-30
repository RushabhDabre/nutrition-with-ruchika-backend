package com.dietitian.service.notificationservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.notificationmodels.Notification;
import com.dietitian.models.notificationmodels.NotificationType;
import com.dietitian.models.consultationmodels.ConsultationPlanPayment;
import com.dietitian.repository.notificationrepository.NotificationRepository;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void createBookingConfirmedNotification(ConsultationBooking booking) {
        String dedupeKey = "BOOKING_CONFIRMED:" + booking.getId();

        repository.insertIfAbsent(
                UUID.randomUUID(),
                NotificationType.BOOKING_CONFIRMED.name(),
                "New consultation booked",
                booking.getName()
                        + " booked a consultation for "
                        + booking.getBookingDate()
                        + " at "
                        + booking.getSlotStartTime(),
                booking.getId(),
                false,
                dedupeKey,
                LocalDateTime.now()
        );
    }


    @Transactional
    public void createPlanPaymentReceivedNotification(ConsultationBooking booking, ConsultationPlanPayment payment) {
        String dedupeKey = "PAYMENT_RECEIVED:" + payment.getId();

        repository.insertIfAbsent(
                UUID.randomUUID(),
                NotificationType.PAYMENT_RECEIVED.name(),
                "Program payment received",
                booking.getName()
                        + " paid ₹"
                        + payment.getAmountInr()
                        + " for the "
                        + payment.getPlanNameSnapshot()
                        + " plan.",
                booking.getId(),
                false,
                dedupeKey,
                LocalDateTime.now()
        );
    }

    public List<Notification> getNotifications() {
        return repository.findTop50ByOrderByCreatedAtDesc();
    }

    public long getUnreadCount() {
        return repository.countByIsReadFalse();
    }

    @Transactional
    public void markAsRead(@NonNull UUID id) {
        Notification notification = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Notification not found"));

        notification.setIsRead(true);
        repository.save(notification);
    }

    @Transactional
    public void markAllAsRead() {
        List<Notification> notifications = repository.findTop50ByOrderByCreatedAtDesc();
        notifications.forEach(notification -> notification.setIsRead(true));
        repository.saveAll(notifications);
    }
}
