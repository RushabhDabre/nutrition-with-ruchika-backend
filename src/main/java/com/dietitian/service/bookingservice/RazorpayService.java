package com.dietitian.service.bookingservice;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Payment;
import java.util.List;

import lombok.Getter;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Service;

@Service
public class RazorpayService {

    private static final Logger log = LoggerFactory.getLogger(RazorpayService.class);

    @Getter
    @Value("${razorpay.key-id}")
    private String keyId;

    @Value("${razorpay.key-secret}")
    private String keySecret;

    @Value("${razorpay.webhook-secret}")
    private String webhookSecret;

    @Getter
    @Value("${app.consultation-fee-inr}")
    private int consultationFeeInr;

    public int getConsultationFeeInr() {
        return consultationFeeInr;
    }

    public String getKeyId() {
        return keyId;
    }

    /**
     * Creates a Razorpay order for the consultation fee.
     * Amount MUST be computed server-side (never trust a client-supplied
     * amount) - that's the whole point of this step.
     */
    public Order createOrder(String receiptId) throws RazorpayException {
        return createOrder(receiptId, consultationFeeInr);
    }

    public Order createOrder(String receiptId, int amountInr) throws RazorpayException {
        RazorpayClient client = new RazorpayClient(keyId, keySecret);

        JSONObject orderRequest = new JSONObject();
        orderRequest.put("amount", amountInr * 100); // paise
        orderRequest.put("currency", "INR");
        orderRequest.put("receipt", receiptId);

        return client.orders.create(orderRequest);
    }

    /**
     * Verifies that a completed payment is genuine by recomputing the
     * HMAC-SHA256 signature server-side with our secret key and comparing
     * it to what Razorpay's checkout returned. This is the step that
     * actually proves money moved - never skip it or trust the frontend's
     * word alone.
     */
    public boolean verifySignature(String orderId, String paymentId, String signature) {
        try {
            String payload = orderId + "|" + paymentId;
            return verifyHmacSha256(payload, signature, keySecret);
        } catch (Exception e) {
            log.warn(
                    "Payment signature verification error orderId={} paymentId={}",
                    orderId,
                    paymentId,
                    e);
            return false;
        }
    }

    /**
     * Verifies Razorpay's webhook signature against the exact raw request body.
     * Webhooks use a dedicated webhook secret, not the API key secret.
     */
    public boolean verifyWebhookSignature(String rawBody, String signature) {
        try {
            return verifyHmacSha256(rawBody, signature, webhookSecret);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean verifyHmacSha256(String payload, String expectedSignature, String secret) throws Exception {
        if (payload == null || expectedSignature == null || secret == null || secret.isBlank()) {
            return false;
        }

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));

        byte[] expected = hexToBytes(expectedSignature);
        return MessageDigest.isEqual(digest, expected);
    }

    private byte[] hexToBytes(String value) {
        if (value.length() % 2 != 0) {
            throw new IllegalArgumentException("Invalid hexadecimal signature.");
        }

        byte[] bytes = new byte[value.length() / 2];
        for (int i = 0; i < value.length(); i += 2) {
            int high = Character.digit(value.charAt(i), 16);
            int low = Character.digit(value.charAt(i + 1), 16);
            if (high < 0 || low < 0) {
                throw new IllegalArgumentException("Invalid hexadecimal signature.");
            }
            bytes[i / 2] = (byte) ((high << 4) + low);
        }
        return bytes;
    }

    public String getOrderStatus(String orderId) {
        try {
            RazorpayClient client = new RazorpayClient(keyId, keySecret);
            Order order = client.orders.fetch(orderId);
            return order.get("status");
        } catch (RazorpayException e) {
            String message = e.getMessage();

            if (message != null && message.contains("The id provided does not exist")) {
                log.warn("Razorpay order not found during recovery. orderId={}", orderId);
                return null;
            }

            log.error("Could not retrieve Razorpay order status. orderId={}", orderId, e);
            throw new RuntimeException("Could not retrieve payment status.");
        }
    }

    public String getCapturedPaymentId(String orderId) {
        try {
            RazorpayClient client = new RazorpayClient(keyId, keySecret);

            List<Payment> payments = client.orders.fetchPayments(orderId);

            return payments.stream()
                    .filter(payment -> "captured".equalsIgnoreCase(
                            payment.get("status").toString()))
                    .map(payment -> payment.get("id").toString())
                    .findFirst()
                    .orElse(null);

        } catch (Exception e) {
            log.error("Could not retrieve Razorpay payment orderId={}", orderId, e);
            throw new RuntimeException(
                    "Could not retrieve Razorpay payment for order.",
                    e);
        }
    }
}
