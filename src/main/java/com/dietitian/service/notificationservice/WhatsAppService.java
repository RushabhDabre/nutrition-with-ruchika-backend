package com.dietitian.service.notificationservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

    @Value("${whatsapp.api.admin-phone:}")
    private String adminPhone;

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

    /**
     * Sends a direct plain text message (no template) via WhatsApp Cloud API to the admin.
     */
    public boolean sendAdminTextMessage(String messageText) {
        if (adminPhone == null || adminPhone.isBlank()) {
            log.warn("Admin WhatsApp phone number (whatsapp.api.admin-phone) not configured. Skipping admin notification.");
            return false;
        }

        if (apiToken == null || apiToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank()) {
            log.warn("WhatsApp API credentials not configured. Skipping admin notification.");
            return false;
        }

        String phone = adminPhone.replaceAll("\\D", "");
        if (phone.length() == 10) {
            phone = "91" + phone;
        }

        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", phone,
                "type", "text",
                "text", Map.of(
                        "preview_url", true,
                        "body", messageText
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
            log.info("Sending free WhatsApp plain text to admin: {}", phone);

            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("WhatsApp message sent successfully to admin ({})", phone);
                return true;
            } else {
                log.error("WhatsApp API returned non-success response for admin: {}", response.getBody());
                return false;
            }
        } catch (Exception e) {
            log.error("Failed to send WhatsApp plain text message to admin ({}): {}", phone, e.getMessage());
            return false;
        }
    }

    /**
     * Sends an interactive message with quick-reply buttons (auto-suggestions) to the admin.
     * Tapping a button sends an immediate response back, resetting Meta's 24-hour service window.
     * If interactive buttons fail, automatically falls back to standard text message.
     */
    public boolean sendAdminInteractiveButtonMessage(String messageText, List<Map<String, String>> buttons) {
        if (adminPhone == null || adminPhone.isBlank()) {
            log.warn("Admin WhatsApp phone number (whatsapp.api.admin-phone) not configured. Skipping admin notification.");
            return false;
        }

        if (apiToken == null || apiToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank()) {
            log.warn("WhatsApp API credentials not configured. Skipping admin notification.");
            return false;
        }

        String phone = adminPhone.replaceAll("\\D", "");
        if (phone.length() == 10) {
            phone = "91" + phone;
        }

        List<Map<String, Object>> buttonList = buttons.stream()
                .map(btn -> Map.<String, Object>of(
                        "type", "reply",
                        "reply", Map.of(
                                "id", btn.get("id"),
                                "title", btn.get("title")
                        )
                ))
                .collect(Collectors.toList());

        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", "individual",
                "to", phone,
                "type", "interactive",
                "interactive", Map.of(
                        "type", "button",
                        "body", Map.of("text", messageText),
                        "action", Map.of("buttons", buttonList)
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
            log.info("Sending interactive WhatsApp buttons message to admin: {}", phone);

            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("WhatsApp interactive buttons message sent successfully to admin ({})", phone);
                return true;
            } else {
                log.warn("WhatsApp interactive button API returned status: {}, falling back to plain text", response.getStatusCode());
                return sendAdminTextMessage(messageText);
            }
        } catch (Exception e) {
            log.warn("Failed to send WhatsApp interactive buttons to admin ({}), falling back to plain text: {}", phone, e.getMessage());
            return sendAdminTextMessage(messageText);
        }
    }

    /**
     * Notifies Dietitian (Admin) when an appointment confirmation has been sent to client,
     * equipped with quick-reply buttons: [Acknowledge 👍] and [Understood ✅].
     */
    public boolean sendAdminBookingNotification(ConsultationBooking booking) {
        String timeFormatted = booking.getSlotStartTime().format(DateTimeFormatter.ofPattern("h:mm a"));
        String dateFormatted = booking.getBookingDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"));

        String text = String.format(
                "🔔 *New Consultation Booking!*\n\n" +
                "👤 *Client:* %s\n" +
                "📅 *Date & Time:* %s on %s\n" +
                "📞 *Client Phone:* %s\n" +
                "📧 *Client Email:* %s\n" +
                "🎯 *Goal:* %s\n" +
                "🔗 *Meeting Link:* %s\n\n" +
                "✅ Appointment confirmation has been sent to the client.",
                booking.getName(),
                timeFormatted,
                dateFormatted,
                booking.getPhone(),
                booking.getEmail(),
                booking.getGoal() != null ? booking.getGoal() : "General Consultation",
                booking.getMeetingLink() != null ? booking.getMeetingLink() : "Pending"
        );

        List<Map<String, String>> buttons = List.of(
                Map.of("id", "ack_booking_" + booking.getId(), "title", "Acknowledge 👍"),
                Map.of("id", "understood_booking_" + booking.getId(), "title", "Understood ✅")
        );

        return sendAdminInteractiveButtonMessage(text, buttons);
    }

    /**
     * 1-hour reminder for Dietitian (Admin) to join the consultation meeting,
     * equipped with quick-reply buttons: [I'm Ready 👍] and [Acknowledged ✅].
     */
    public boolean sendAdminMeetingReminder(ConsultationBooking booking) {
        String timeFormatted = booking.getSlotStartTime().format(DateTimeFormatter.ofPattern("h:mm a"));
        String dateFormatted = booking.getBookingDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"));

        String text = String.format(
                "⏰ *Reminder: Consultation in 1 Hour!*\n\n" +
                "👤 *Client:* %s\n" +
                "🕒 *Time:* %s (%s)\n" +
                "📞 *Phone:* %s\n" +
                "🔗 *Meeting Link:* %s\n\n" +
                "Please be ready to join the meeting on time.",
                booking.getName(),
                timeFormatted,
                dateFormatted,
                booking.getPhone(),
                booking.getMeetingLink() != null ? booking.getMeetingLink() : "N/A"
        );

        List<Map<String, String>> buttons = List.of(
                Map.of("id", "ready_reminder_" + booking.getId(), "title", "I'm Ready 👍"),
                Map.of("id", "ack_reminder_" + booking.getId(), "title", "Acknowledged ✅")
        );

        return sendAdminInteractiveButtonMessage(text, buttons);
    }
}

