package com.dietitian.service.webhookservice;

import com.dietitian.models.webhookmodels.RazorpayWebhookEvent;
import com.dietitian.repository.webhookrepository.RazorpayWebhookEventRepository;
import com.dietitian.service.bookingservice.BookingService;
import com.dietitian.service.bookingservice.RazorpayService;
import com.dietitian.service.consultationservice.ConsultationPlanService;
import org.json.JSONObject;
import org.springframework.stereotype.Service;

@Service
public class RazorpayWebhookService {

    private final RazorpayService razorpayService;
    private final RazorpayWebhookEventRepository webhookEventRepository;
    private final BookingService bookingService;
    private final ConsultationPlanService consultationPlanService;

    public RazorpayWebhookService(
            RazorpayService razorpayService,
            RazorpayWebhookEventRepository webhookEventRepository,
            BookingService bookingService,
            ConsultationPlanService consultationPlanService) {
        this.razorpayService = razorpayService;
        this.webhookEventRepository = webhookEventRepository;
        this.bookingService = bookingService;
        this.consultationPlanService = consultationPlanService;
    }

    /**
     * Handles Razorpay webhook delivery. The raw request body must be used
     * for signature verification; do not parse and re-serialize it first.
     */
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
            case "payment.captured" -> handlePaymentCaptured(payload);
            case "payment_link.paid" -> handlePaymentLinkPaid(payload);
            case "payment_link.expired" -> handlePaymentLinkState(payload, com.dietitian.models.consultationmodels.PaymentLinkStatus.EXPIRED);
            case "payment_link.cancelled" -> handlePaymentLinkState(payload, com.dietitian.models.consultationmodels.PaymentLinkStatus.CANCELLED);
            default -> {
                // Ignore unrelated webhook events, but mark them processed so
                // Razorpay does not keep retrying events we intentionally don't use.
            }
        }

        event.setProcessedAt(java.time.LocalDateTime.now());
        webhookEventRepository.save(event);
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


    private void handlePaymentLinkState(JSONObject payload, com.dietitian.models.consultationmodels.PaymentLinkStatus status) {
        JSONObject eventPayload = payload.optJSONObject("payload");
        JSONObject paymentLink = eventPayload == null ? null : eventPayload
                .optJSONObject("payment_link")
                .optJSONObject("entity");

        if (paymentLink == null) {
            throw new IllegalArgumentException("Payment link webhook is missing payment link data.");
        }

        String paymentLinkId = paymentLink.optString("id", "");
        if (paymentLinkId.isBlank()) {
            throw new IllegalArgumentException("Payment link webhook is missing payment link ID.");
        }

        consultationPlanService.markPaymentLinkStatus(paymentLinkId, status);
    }

    private void handlePaymentLinkPaid(JSONObject payload) {
        JSONObject eventPayload = payload.optJSONObject("payload");
        JSONObject paymentLink = eventPayload == null ? null : eventPayload
                .optJSONObject("payment_link")
                .optJSONObject("entity");

        if (paymentLink == null) {
            throw new IllegalArgumentException("payment_link.paid payload is missing payment link data.");
        }

        String paymentLinkId = paymentLink.optString("id", "");
        String linkStatus = paymentLink.optString("status", "");
        long amountPaise = paymentLink.optLong("amount_paid", 0L);

        if (paymentLinkId.isBlank()) {
            throw new IllegalArgumentException("Payment link webhook is missing payment link ID.");
        }

        if (!"paid".equalsIgnoreCase(linkStatus)) {
            return;
        }

        JSONObject payment = eventPayload == null ? null : eventPayload
                .optJSONObject("payment")
                .optJSONObject("entity");
        String paymentId = payment == null ? "" : payment.optString("id", "");
        if (paymentId.isBlank()) {
            paymentId = null;
        }
        if (amountPaise <= 0L && payment != null) {
            amountPaise = payment.optLong("amount", 0L);
        }

        consultationPlanService.markPaymentLinkPaid(paymentLinkId, paymentId, amountPaise);
    }

    private void confirmFromWebhook(String orderId, String paymentId, long amountPaise) {
        if (orderId.isBlank() || paymentId.isBlank()) {
            throw new IllegalArgumentException("Webhook is missing Razorpay order/payment ID.");
        }

        try {
            bookingService.confirmPaidBookingByWebhook(orderId, paymentId, amountPaise);
        } catch (Exception e) {
            // If it's already confirmed or not found, just log and ignore to let the webhook return 200 OK
            System.err.println("Ignored webhook confirmation error for order " + orderId + ": " + e.getMessage());
        }
}
}
