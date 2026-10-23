package com.dietitian.repository.notificationrepository;

import com.dietitian.models.notificationmodels.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findTop50ByOrderByCreatedAtDesc();

    long countByIsReadFalse();

    /**
     * Postgres-only atomic insert. ON CONFLICT avoids the check-then-save race
     * when browser verification and Razorpay webhook confirm the same booking
     * at nearly the same time.
     */
    @Modifying
    @Query(value = """
            INSERT INTO notifications
                (id, type, title, message, booking_id, is_read, dedupe_key, created_at)
            VALUES
                (:id, :type, :title, :message, :bookingId, :isRead, :dedupeKey, :createdAt)
            ON CONFLICT (dedupe_key) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("id") UUID id,
            @Param("type") String type,
            @Param("title") String title,
            @Param("message") String message,
            @Param("bookingId") UUID bookingId,
            @Param("isRead") boolean isRead,
            @Param("dedupeKey") String dedupeKey,
            @Param("createdAt") LocalDateTime createdAt
    );

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.bookingId = :bookingId")
    void deleteByBookingId(@Param("bookingId") UUID bookingId);
}