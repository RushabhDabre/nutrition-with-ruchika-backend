package com.dietitian.service.consultationservice;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Service
public class RazorpayPaymentLinkService {

    private static final Logger log = LoggerFactory.getLogger(RazorpayPaymentLinkService.class);

    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public RazorpayPaymentLinkService(
            ObjectMapper objectMapper,
            @Value("${razorpay.key-id}") String keyId,
            @Value("${razorpay.key-secret}") String keySecret) {
        this.objectMapper = objectMapper;
        String credentials = Base64.getEncoder().encodeToString(
                (keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
        this.restClient = RestClient.builder()
                .baseUrl("https://api.razorpay.com/v1")
                .defaultHeader("Authorization", "Basic " + credentials)
                .build();
    }

    public PaymentLinkResult createPaymentLink(
            String referenceId,
            int amountInr,
            String description,
            String customerName,
            String customerEmail,
            String customerPhone,
            long expireByEpochSeconds) {
        Map<String, Object> customer = new HashMap<>();
        customer.put("name", customerName);
        customer.put("email", customerEmail);
        customer.put("contact", customerPhone);

        Map<String, Object> notify = new HashMap<>();
        notify.put("email", false);
        notify.put("sms", false);

        Map<String, Object> notes = new HashMap<>();
        notes.put("reference_id", referenceId);

        Map<String, Object> body = new HashMap<>();
        body.put("amount", amountInr * 100L);
        body.put("currency", "INR");
        body.put("accept_partial", false);
        body.put("reference_id", referenceId);
        body.put("description", description);
        body.put("customer", customer);
        body.put("notify", notify);
        body.put("reminder_enable", true);
        body.put("expire_by", expireByEpochSeconds);
        body.put("notes", notes);

        try {
            String response = restClient.post()
                    .uri("/payment_links")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode json = objectMapper.readTree(response);
            String id = json.path("id").asText(null);
            String shortUrl = json.path("short_url").asText(null);
            long actualExpireBy = json.path("expire_by").asLong(expireByEpochSeconds);

            if (id == null || id.isBlank() || shortUrl == null || shortUrl.isBlank()) {
                throw new IllegalStateException("Razorpay did not return a valid payment link.");
            }

            return new PaymentLinkResult(id, shortUrl, actualExpireBy);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create payment link. Please try again.", ex);
        }
    }

    public PaymentLinkSnapshot fetchPaymentLink(String paymentLinkId) {
        try {
            JsonNode json = restClient.get()
                    .uri("/payment_links/{id}", paymentLinkId)
                    .retrieve()
                    .body(JsonNode.class);

            return toSnapshot(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not fetch payment link status. Please try again.", ex);
        }
    }

    public boolean cancelPaymentLink(String paymentLinkId) {
        if (paymentLinkId == null || paymentLinkId.isBlank()) {
            return false;
        }
        try {
            restClient.post()
                    .uri("/payment_links/{id}/cancel", paymentLinkId)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Successfully cancelled Razorpay payment link {}", paymentLinkId);
            return true;
        } catch (Exception ex) {
            log.warn("Could not cancel Razorpay payment link {}: {}", paymentLinkId, ex.getMessage());
            return false;
        }
    }

    public PaymentLinkSnapshot findPaymentLinkByReferenceId(String referenceId) {
        try {
            JsonNode json = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/payment_links")
                            .queryParam("reference_id", referenceId)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);

            JsonNode items = json == null ? null : json.path("items");
            if (items == null || !items.isArray() || items.isEmpty()) {
                return null;
            }

            return toSnapshot(items.get(0));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not find payment link by reference. Please try again.", ex);
        }
    }

    private PaymentLinkSnapshot toSnapshot(JsonNode json) {
        String status = json.path("status").asText("");
        String paymentId = null;
        JsonNode payments = json.path("payments");
        if (payments.isArray() && !payments.isEmpty()) {
            JsonNode payment = payments.get(0);
            String id = payment.path("payment_id").asText(null);
            if (id == null || id.isBlank()) {
                id = payment.path("id").asText(null);
            }
            if (id != null && !id.isBlank()) {
                paymentId = id;
            }
        }

        long amountPaidPaise = json.path("amount_paid").asLong(0L);
        long expireByEpochSeconds = json.path("expire_by").asLong(0L);
        String paymentLinkId = json.path("id").asText(null);
        String shortUrl = json.path("short_url").asText(null);
        return new PaymentLinkSnapshot(status, paymentId, amountPaidPaise, expireByEpochSeconds, paymentLinkId,
                shortUrl);
    }

    public record PaymentLinkResult(String paymentLinkId, String shortUrl, long expireByEpochSeconds) {
    }

    public record PaymentLinkSnapshot(
            String status,
            String paymentId,
            long amountPaidPaise,
            long expireByEpochSeconds,
            String paymentLinkId,
            String shortUrl) {
    }

    public static long epochSecondsFromNow(int days) {
        return Instant.now().plusSeconds(days * 24L * 60L * 60L).getEpochSecond();
    }
}
