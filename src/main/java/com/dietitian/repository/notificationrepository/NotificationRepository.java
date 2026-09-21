package com.dietitian.repository.notificationrepository;

import com.dietitian.models.notificationmodels.Notification;
import com.dietitian.models.notificationmodels.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository
        extends JpaRepository<Notification, UUID> {

    List<Notification> findTop50ByOrderByCreatedAtDesc();

    long countByIsReadFalse();

    boolean existsByTypeAndBookingId(
            NotificationType type,
            UUID bookingId
    );
}