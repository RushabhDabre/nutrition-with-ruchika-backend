package com.dietitian.booking;

import com.dietitian.dto.BookingIntakeRequest;
import com.dietitian.dto.CreateOrderResponse;
import com.razorpay.Order;
import com.razorpay.RazorpayException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class BookingService {

    private final ConsultationBookingRepository repository;
    private final RazorpayService razorpayService;
    private final BookingEmailService emailService;

    @Value("${app.meeting-link}")
    private String meetingLink;

    public BookingService(ConsultationBookingRepository repository,
                           RazorpayService razorpayService,
                           BookingEmailService emailService) {
        this.repository = repository;
        this.razorpayService = razorpayService;
        this.emailService = emailService;
    }

    /**
     * Step 1: client submits the intake form. We create a Razorpay order
     * and save a PENDING booking row keyed by that order id. Nothing is
     * confirmed yet - that only happens once payment is verified.
     */
    @Transactional
    public CreateOrderResponse createOrder(BookingIntakeRequest request) {
        ConsultationBooking booking = new ConsultationBooking();
        booking.setName(request.getName());
        booking.setAge(request.getAge());
        booking.setGender(request.getGender());
        booking.setWeightKg(request.getWeightKg());
        booking.setHeightCm(request.getHeightCm());
        booking.setGoal(request.getGoal());
        booking.setPhone(request.getPhone());
        booking.setEmail(request.getEmail());
        booking.setCity(request.getCity());
        booking.setDietType(request.getDietType());
        booking.setMedication(request.getMedication());
        booking.setPreferredSlot(request.getPreferredSlot());
        booking.setAmountPaidInr(razorpayService.getConsultationFeeInr());
        booking.setStatus(BookingStatus.PENDING);

        try {
            Order order = razorpayService.createOrder("consult_" + System.currentTimeMillis());
            booking.setRazorpayOrderId(order.get("id"));
            repository.save(booking);

            return new CreateOrderResponse(
                    order.get("id"),
                    Long.parseLong(order.get("amount").toString()),
                    order.get("currency"),
                    razorpayService.getKeyId()
            );
        } catch (RazorpayException e) {
            throw new RuntimeException("Could not create payment order. Please try again.", e);
        }
    }

    /**
     * Step 2: called after the Razorpay checkout popup completes. We
     * independently verify the signature server-side - this is what
     * actually proves the payment is real. Only then do we mark the
     * booking confirmed and fire off both emails.
     */
    @Transactional
    public ConsultationBooking verifyPayment(String orderId, String paymentId, String signature) {
        boolean valid = razorpayService.verifySignature(orderId, paymentId, signature);
        if (!valid) {
            throw new SecurityException("Payment verification failed. Signature mismatch.");
        }

        ConsultationBooking booking = repository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new NoSuchElementException("Booking not found for this order"));

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setRazorpayPaymentId(paymentId);
        booking.setMeetingLink(meetingLink);
        booking.setConfirmedAt(java.time.LocalDateTime.now());
        repository.save(booking);

        // Payment + booking are already durably saved at this point - email
        // is best-effort and failures are logged, not thrown, inside the
        // email service, so a flaky SMTP connection never undoes a
        // successful, verified payment.
        emailService.sendClientConfirmation(booking);
        emailService.sendAdminNotification(booking);

        return booking;
    }

    public List<ConsultationBooking> getConfirmedBookings() {
        return repository.findByStatusOrderByConfirmedAtDesc(BookingStatus.CONFIRMED);
    }
}
