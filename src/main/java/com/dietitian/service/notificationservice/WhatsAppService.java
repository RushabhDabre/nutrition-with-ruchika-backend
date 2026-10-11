package com.dietitian.service.notificationservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.format.DateTimeFormatter;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class WhatsAppService {

    @Value("${whatsapp.api.url:https://graph.facebook.com/v26.0}")
    private String apiUrl;

    @Value("${whatsapp.api.phone-number-id:}")
    private String phoneNumberId;

    @Value("${whatsapp.api.token:}")
    private String apiToken;

    @Value("${whatsapp.api.template.reminder:meeting_reminder}")
    private String reminderTemplateName;

    private final RestTemplate restTemplate = new RestTemplate();
    @Value("${whatsapp.api.template.confirmation:booking_confirmation}")
    private String confirmationTemplateName;

    public boolean sendBookingConfirmation(ConsultationBooking booking) {
        if (apiToken == null || apiToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank()) {
            log.warn("WhatsApp API credentials not configured. Skipping confirmation for booking {}", booking.getId());
            return false;
        }

        if (booking.getPhone() == null || booking.getPhone().isBlank()) {
            log.warn("No phone number for booking {}. Cannot send WhatsApp.", booking.getId());
            return false;
        }

        String phone = booking.getPhone().replaceAll("\\D", "");
        if (phone.length() == 10) {
            phone = "91" + phone;
        }

        String timeFormatted = booking.getSlotStartTime().format(DateTimeFormatter.ofPattern("h:mm a"));
        String dateFormatted = booking.getBookingDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"));

        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", phone,
                "type", "template",
                "template", Map.of(
                        "name", confirmationTemplateName,
                        "language", Map.of("code", "en"),
                        "components", new Object[]{
                                Map.of(
                                        "type", "body",
                                        "parameters", new Object[]{
                                                Map.of("type", "text", "text", booking.getName()),
                                                Map.of("type", "text", "text", timeFormatted + " on " + dateFormatted)
                                        }
                                )
                        }
                )
        );

        try {
            String cleanToken = apiToken.trim();
            String cleanUrl = apiUrl.trim();
            String cleanPhoneId = phoneNumberId.trim();

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(cleanToken);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            String url = cleanUrl + "/" + cleanPhoneId + "/messages";
            log.info("DEBUG - Sending WhatsApp to phone: {} using URL: {}", phone, url);
            log.info("DEBUG - Token prefix: {}", cleanToken.length() > 10 ? cleanToken.substring(0, 10) : "short-token");
            
            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);
            
            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("WhatsApp confirmation sent successfully to {} for booking {}", phone, booking.getId());
                return true;
            } else {
                log.error("WhatsApp API returned non-success response: {}", response.getBody());
                return false;
            }
        } catch (Exception e) {
            log.error("Failed to send WhatsApp confirmation to {}", phone, e);
            return false;
        }
    }

    public boolean sendMeetingReminder(ConsultationBooking booking) {
        if (apiToken == null || apiToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank()) {
            log.warn("WhatsApp API credentials not configured. Skipping reminder for booking {}", booking.getId());
            return false;
        }

        if (booking.getPhone() == null || booking.getPhone().isBlank()) {
            log.warn("No phone number for booking {}. Cannot send WhatsApp.", booking.getId());
            return false;
        }

        // Clean phone number: remove all non-digits. Ensure country code is present.
        String phone = booking.getPhone().replaceAll("\\D", "");
        if (phone.length() == 10) {
            phone = "91" + phone; // Default to India if only 10 digits provided
        }

        String timeFormatted = booking.getSlotStartTime().format(DateTimeFormatter.ofPattern("h:mm a"));
        String dateFormatted = booking.getBookingDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"));

        // Format required by Meta API for templates
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", phone,
                "type", "template",
                "template", Map.of(
                        "name", reminderTemplateName,
                        "language", Map.of("code", "en"),
                        "components", new Object[]{
                                Map.of(
                                        "type", "body",
                                        "parameters", new Object[]{
                                                Map.of("type", "text", "text", booking.getName()),
                                                Map.of("type", "text", "text", timeFormatted + " on " + dateFormatted)
                                        }
                                )
                                // Assuming dynamic URL is NOT used to keep it simple and less prone to Meta template rejection.
                                // Instead, the meeting link can be a parameter in the body.
                        }
                )
        );

        try {
            String cleanToken = apiToken.trim();
            String cleanUrl = apiUrl.trim();
            String cleanPhoneId = phoneNumberId.trim();
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(cleanToken);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            String url = cleanUrl + "/" + cleanPhoneId + "/messages";
            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);
            
            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("WhatsApp reminder sent successfully to {} for booking {}", phone, booking.getId());
                return true;
            } else {
                log.error("WhatsApp API returned non-success response: {}", response.getBody());
                return false;
            }
        } catch (Exception e) {
            log.error("Failed to send WhatsApp reminder to {}", phone, e);
            return false;
        }
    }
}

