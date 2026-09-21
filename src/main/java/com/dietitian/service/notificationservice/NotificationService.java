package com.dietitian.service.notificationservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.notificationmodels.Notification;
import com.dietitian.models.notificationmodels.NotificationType;
import com.dietitian.repository.notificationrepository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public void createBookingConfirmedNotification(
            ConsultationBooking booking
    ) {

        if (repository.existsByTypeAndBookingId(
                NotificationType.BOOKING_CONFIRMED,
                booking.getId()
        )) {
            return;
        }

        Notification notification = new Notification();

        notification.setType(NotificationType.BOOKING_CONFIRMED);

        notification.setTitle("New consultation booked");

        notification.setMessage(
                booking.getName()
                        + " booked a consultation for "
                        + booking.getBookingDate()
                        + " at "
                        + booking.getSlotStartTime()
        );

        notification.setBookingId(booking.getId());

        notification.setIsRead(false);

        notification.setDedupeKey(
                "BOOKING_CONFIRMED:" + booking.getId()
        );

        repository.save(notification);
    }

    public List<Notification> getNotifications() {
        return repository.findTop50ByOrderByCreatedAtDesc();
    }

    public long getUnreadCount() {
        return repository.countByIsReadFalse();
    }

    @Transactional
    public void markAsRead(UUID id) {

        Notification notification = repository.findById(id)
                .orElseThrow(() ->
                        new NoSuchElementException(
                                "Notification not found"
                        )
                );

        notification.setIsRead(true);

        repository.save(notification);
    }

    @Transactional
    public void markAllAsRead() {

        List<Notification> notifications =
                repository.findTop50ByOrderByCreatedAtDesc();

        notifications.forEach(
                notification -> notification.setIsRead(true)
        );

        repository.saveAll(notifications);
    }
}