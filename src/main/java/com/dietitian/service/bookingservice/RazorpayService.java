package com.dietitian.service.bookingservice;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RazorpayService {

    @Value("${razorpay.key-id}")
    private String keyId;

    @Value("${razorpay.key-secret}")
    private String keySecret;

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
        RazorpayClient client = new RazorpayClient(keyId, keySecret);

        JSONObject orderRequest = new JSONObject();
        orderRequest.put("amount", consultationFeeInr * 100); // paise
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
            JSONObject options = new JSONObject();
            options.put("razorpay_order_id", orderId);
            options.put("razorpay_payment_id", paymentId);
            options.put("razorpay_signature", signature);
            return Utils.verifyPaymentSignature(options, keySecret);
        } catch (RazorpayException e) {
            return false;
        }
    }
}
