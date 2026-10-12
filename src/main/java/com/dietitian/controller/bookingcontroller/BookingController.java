package com.dietitian.controller.bookingcontroller;

import com.dietitian.dto.*;

import com.dietitian.service.bookingservice.BookingService;
import com.dietitian.models.bookingmodels.ConsultationBooking;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/bookings/create-order")
    public ResponseEntity<CreateOrderResponse> createOrder(@Valid @RequestBody BookingIntakeRequest request) {
        return ResponseEntity.ok(bookingService.createOrder(request));
    }

    @PostMapping("/bookings/verify-payment")
    public ResponseEntity<?> verifyPayment(@Valid @RequestBody VerifyPaymentRequest request) {
        ConsultationBooking booking = bookingService.verifyPayment(
                request.getRazorpayOrderId(),
                request.getRazorpayPaymentId(),
                request.getRazorpaySignature()
        );
        return ResponseEntity.ok(new VerifyPaymentResponse(true, booking));
    }

    @GetMapping("/bookings/availability")
    public ResponseEntity<List<SlotAvailability>> getAvailability(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(bookingService.getAvailableSlots(date));
    }

    @GetMapping("/bookings/availability-range")
    public ResponseEntity<List<DateAvailability>> getAvailabilityRange(
            @RequestParam(defaultValue = "7") int days) {
        if (days < 1 || days > 30) {
            throw new IllegalArgumentException("days must be between 1 and 30");
        }
        return ResponseEntity.ok(bookingService.getAvailabilityRange(days));
    }

    /**
     * Moved under /api/admin/** for a single consistent security rule
     * covering all admin-only endpoints (bookings list, content CRUD).
     */
    @GetMapping("/admin/bookings")
    public ResponseEntity<List<ConsultationBooking>> getBookings() {
        return ResponseEntity.ok(bookingService.getConfirmedBookings());
    }

    @GetMapping("/admin/bookings/unviewed-count")
    public ResponseEntity<Long> getUnviewedBookingCount() {
        return ResponseEntity.ok(
                bookingService.getUnviewedConfirmedBookingCount()
        );
    }

    @PatchMapping("/admin/bookings/{id}/meeting-status")
    public ResponseEntity<ConsultationBooking> updateMeetingStatus(
            @PathVariable UUID id,
            @Valid @RequestBody MeetingStatusRequest request
    ) {
        return ResponseEntity.ok(
                bookingService.updateMeetingStatus(id, request.getStatus())
        );
    }

    @PatchMapping("/admin/bookings/{id}/viewed")
    public ResponseEntity<Void> markBookingAsViewed(
            @PathVariable UUID id
    ) {
        bookingService.markAsViewed(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/admin/bookings/{id}/client-workspace")
    public ResponseEntity<ConsultationBooking> updateClientWorkspace(
            @PathVariable UUID id,
            @RequestBody ClientWorkspaceRequest request
    ) {
        return ResponseEntity.ok(
                bookingService.updateClientWorkspace(id, request.getDriveFolderUrl(), request.getClinicalNotes())
        );
    }

        @GetMapping("/bookings/payment-status")
        public ResponseEntity<PaymentRecoveryResponse> getPaymentRecoveryStatus(
                @RequestParam String orderId
        ) {
            return ResponseEntity.ok(
                    bookingService.getPaymentRecoveryStatus(orderId)
            );
        }

    record VerifyPaymentResponse(boolean success, ConsultationBooking booking) {}
}
