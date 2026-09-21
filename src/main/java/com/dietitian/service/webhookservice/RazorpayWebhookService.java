package com.dietitian.service.webhookservice;

import com.dietitian.models.bookingmodels.BookingStatus;
import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.webhookmodels.RazorpayWebhookEvent;
import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import com.dietitian.repository.webhookrepository.RazorpayWebhookEventRepository;
import com.dietitian.service.bookingservice.BookingService;
import com.dietitian.service.bookingservice.RazorpayService;
import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

@Service
public class RazorpayWebhookService {

    private final RazorpayService razorpayService;
    private final ConsultationBookingRepository bookingRepository;
    private final RazorpayWebhookEventRepository webhookEventRepository;
    private final BookingService bookingService;

    public RazorpayWebhookService(
            RazorpayService razorpayService,
            ConsultationBookingRepository bookingRepository,
            RazorpayWebhookEventRepository webhookEventRepository,
            BookingService bookingService) {
        this.razorpayService = razorpayService;
        this.bookingRepository = bookingRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.bookingService = bookingService;
    }

    /**
     * Handles Razorpay webhook delivery. The raw request body must be used
     * for signature verification; do not parse and re-serialize it first.
     */
    @Transactional
    public void handle(String rawBody, String signature, String eventId) {
        if (rawBody == null || rawBody.isBlank()) {
            throw new IllegalArgumentException("Webhook body is empty.");
        }
        if (signature == null || signature.isBlank()) {
            throw new SecurityException("Missing Razorpay webhook signature.");
        }
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("Missing Razorpay event ID.");
        }

        if (!razorpayService.verifyWebhookSignature(rawBody, signature)) {
            throw new SecurityException("Invalid Razorpay webhook signature.");
        }

        JSONObject payload = new JSONObject(rawBody);
        String eventType = payload.optString("event", "");

        // Razorpay can retry the same webhook. Persisting the event ID with a
        // unique DB constraint gives us durable idempotency across restarts.
        if (webhookEventRepository.findByEventId(eventId).isPresent()) {
            return;
        }

        RazorpayWebhookEvent event = new RazorpayWebhookEvent();
        event.setEventId(eventId);
        event.setEventType(eventType);
        webhookEventRepository.save(event);

        switch (eventType) {
            case "order.paid" -> handleOrderPaid(payload);
            case "payment.captured" -> handlePaymentCaptured(payload);
            default -> {
                // Ignore unrelated webhook events, but mark them processed so
                // Razorpay does not keep retrying events we intentionally don't use.
            }
        }

        event.setProcessedAt(java.time.LocalDateTime.now());
        webhookEventRepository.save(event);
    }

    private void handleOrderPaid(JSONObject payload) {
        JSONObject eventPayload = payload.optJSONObject("payload");
        JSONObject order = eventPayload == null ? null : eventPayload
                .optJSONObject("order")
                .optJSONObject("entity");
        JSONObject payment = eventPayload == null ? null : eventPayload
                .optJSONObject("payment")
                .optJSONObject("entity");

        if (order == null || payment == null) {
            throw new IllegalArgumentException("order.paid payload is missing order/payment data.");
        }

        String orderId = order.optString("id", "");
        String paymentId = payment.optString("id", "");
        String orderStatus = order.optString("status", "");
        String paymentStatus = payment.optString("status", "");
        long amountPaise = order.optLong("amount_paid", 0L);
        if (amountPaise <= 0L) {
            amountPaise = order.optLong("amount", 0L);
        }

        if (!"paid".equalsIgnoreCase(orderStatus) || !"captured".equalsIgnoreCase(paymentStatus)) {
            throw new IllegalArgumentException("Webhook payment is not in a captured/paid state.");
        }

        confirmFromWebhook(orderId, paymentId, amountPaise);
    }

    private void handlePaymentCaptured(JSONObject payload) {
        JSONObject eventPayload = payload.optJSONObject("payload");
        JSONObject payment = eventPayload == null ? null : eventPayload
                .optJSONObject("payment")
                .optJSONObject("entity");

        if (payment == null) {
            throw new IllegalArgumentException("payment.captured payload is missing payment data.");
        }

        String orderId = payment.optString("order_id", "");
        String paymentId = payment.optString("id", "");
        String paymentStatus = payment.optString("status", "");
        long amountPaise = payment.optLong("amount", 0L);

        if (!"captured".equalsIgnoreCase(paymentStatus)) {
            return;
        }

        confirmFromWebhook(orderId, paymentId, amountPaise);
    }

    private void confirmFromWebhook(String orderId, String paymentId, long amountPaise) {
        if (orderId.isBlank() || paymentId.isBlank()) {
            throw new IllegalArgumentException("Webhook is missing Razorpay order/payment ID.");
        }

        ConsultationBooking booking = bookingRepository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new NoSuchElementException(
                        "No consultation booking found for Razorpay order " + orderId));

        long expectedPaise = booking.getAmountPaidInr() == null
                ? 0L
                : booking.getAmountPaidInr().longValue() * 100L;

        if (expectedPaise > 0L && amountPaise > 0L && expectedPaise != amountPaise) {
            throw new SecurityException("Webhook amount does not match the consultation amount.");
        }

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            // Browser verify-payment may already have won the race. This is
            // intentionally idempotent.
            if (booking.getRazorpayPaymentId() == null ||
                    booking.getRazorpayPaymentId().equals(paymentId)) {
                bookingService.dispatchPendingConfirmationEmails(booking);
                return;
            }
            throw new SecurityException("Booking is already confirmed with a different payment ID.");
        }

        bookingService.confirmPaidBookingByWebhook(orderId, paymentId, amountPaise);
    }
}
