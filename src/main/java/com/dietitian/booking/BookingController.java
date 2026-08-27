package com.dietitian.booking;

import com.dietitian.dto.BookingIntakeRequest;
import com.dietitian.dto.CreateOrderResponse;
import com.dietitian.dto.VerifyPaymentRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/create-order")
    public ResponseEntity<CreateOrderResponse> createOrder(@Valid @RequestBody BookingIntakeRequest request) {
        return ResponseEntity.ok(bookingService.createOrder(request));
    }

    @PostMapping("/verify-payment")
    public ResponseEntity<?> verifyPayment(@Valid @RequestBody VerifyPaymentRequest request) {
        ConsultationBooking booking = bookingService.verifyPayment(
                request.getRazorpayOrderId(),
                request.getRazorpayPaymentId(),
                request.getRazorpaySignature()
        );
        return ResponseEntity.ok(new VerifyPaymentResponse(true, booking));
    }

    /**
     * NOTE: no authentication on this yet - fine while you're the only one
     * hitting it locally, but add admin auth (reuse the JWT setup from the
     * main platform's User/auth module) before this is exposed publicly.
     */
    @GetMapping
    public ResponseEntity<List<ConsultationBooking>> getBookings() {
        return ResponseEntity.ok(bookingService.getConfirmedBookings());
    }

    record VerifyPaymentResponse(boolean success, ConsultationBooking booking) {}
}
