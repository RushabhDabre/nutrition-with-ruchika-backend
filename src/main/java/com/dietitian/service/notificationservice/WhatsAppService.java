package com.dietitian.service.notificationservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.consultationmodels.ConsultationPlanPayment;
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
public class WhatsAppService {

    @Value("${whatsapp.api.url:https://graph.facebook.com/v20.0}")
    private String apiUrl;

    @Value("${whatsapp.api.phone-number-id:}")
    private String phoneNumberId;

    @Value("${whatsapp.api.token:}")
    private String apiToken;

    @Value("${whatsapp.api.admin-phone:}")
    private String adminPhone;

    @Value("${whatsapp.api.template.confirmation:booking_confirmation}")
    private String confirmationTemplateName;

    @Value("${whatsapp.api.template.reminder:meeting_reminder}")
    private String reminderTemplateName;

    @Value("${whatsapp.api.template.admin-confirmation:admin_booking_alert}")
    private String adminConfirmationTemplateName;

    @Value("${whatsapp.api.template.admin-reminder:admin_meeting_reminder}")
    private String adminReminderTemplateName;

    @Value("${whatsapp.api.template.admin-contact-inquiry:admin_contact_inquiry}")
    private String adminContactInquiryTemplateName;

    @Value("${whatsapp.api.template.client-plan-payment-link:client_plan_payment_link}")
    private String clientPlanPaymentLinkTemplateName;

    @Value("${whatsapp.api.template.client-plan-payment-success:client_plan_payment_success}")
    private String clientPlanPaymentSuccessTemplateName;

    @Value("${whatsapp.api.template.admin-plan-payment-received:admin_plan_payment_received}")
    private String adminPlanPaymentReceivedTemplateName;

    @Value("${whatsapp.api.template.language:en}")
    private String templateLanguage;

    private final RestTemplate restTemplate = new RestTemplate();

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
                        "language", Map.of("code", templateLanguage),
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
                        "language", Map.of("code", templateLanguage),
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
     * Sends a direct plain text message (with preview_url: true) to any phone number.
     */
    public boolean sendTextMessage(String rawPhone, String messageText) {
        if (rawPhone == null || rawPhone.isBlank()) {
            log.warn("Phone number is blank. Skipping WhatsApp message.");
            return false;
        }

        if (apiToken == null || apiToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank()) {
            log.warn("WhatsApp API credentials not configured. Skipping WhatsApp message.");
            return false;
        }

        String phone = rawPhone.replaceAll("\\D", "");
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
            log.info("Sending WhatsApp message to {}: {}", phone, messageText.length() > 60 ? messageText.substring(0, 60) + "..." : messageText);

            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("WhatsApp message sent successfully to {}", phone);
                return true;
            } else {
                log.error("WhatsApp API returned non-success response for {}: {}", phone, response.getBody());
                return false;
            }
        } catch (Exception e) {
            log.error("Failed to send WhatsApp message to {}: {}", phone, e.getMessage());
            return false;
        }
    }

    /**
     * Sends a direct plain text message via WhatsApp Cloud API to the admin.
     */
    public boolean sendAdminTextMessage(String messageText) {
        if (adminPhone == null || adminPhone.isBlank()) {
            log.warn("Admin WhatsApp phone number (whatsapp.api.admin-phone) not configured. Skipping admin notification.");
            return false;
        }
        return sendTextMessage(adminPhone, messageText);
    }

    /**
     * Generic helper to send an approved Meta WhatsApp Utility/Marketing template with body parameters.
     */
    public boolean sendTemplate(String rawPhone, String templateName, List<String> bodyParams) {
        if (apiToken == null || apiToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank()) {
            log.warn("WhatsApp API credentials not configured. Skipping template '{}'.", templateName);
            return false;
        }

        if (rawPhone == null || rawPhone.isBlank()) {
            log.warn("Phone number is blank. Skipping template '{}'.", templateName);
            return false;
        }

        String phone = rawPhone.replaceAll("\\D", "");
        if (phone.length() == 10) {
            phone = "91" + phone;
        }

        Object[] params = bodyParams.stream()
                .map(text -> Map.of("type", "text", "text", text != null ? text : ""))
                .toArray();

        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", phone,
                "type", "template",
                "template", Map.of(
                        "name", templateName,
                        "language", Map.of("code", templateLanguage),
                        "components", new Object[]{
                                Map.of(
                                        "type", "body",
                                        "parameters", params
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
            log.info("Sending WhatsApp template '{}' to phone: {}", templateName, phone);

            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("WhatsApp template '{}' sent successfully to {}", templateName, phone);
                return true;
            } else {
                log.error("WhatsApp API returned non-success response for template '{}': {}", templateName, response.getBody());
                return false;
            }
        } catch (Exception e) {
            log.error("Failed to send WhatsApp template '{}' to {}: {}", templateName, phone, e.getMessage());
            return false;
        }
    }

    /**
     * Sends the consultation plan payment link directly to the client's WhatsApp.
     * Uses approved Utility template ('client_plan_payment_link') so it delivers 24/7/365.
     * Gracefully falls back to formatted text message if template is not yet approved.
     */
    public boolean sendClientPaymentLink(
            ConsultationBooking booking,
            String planName,
            Integer amountInr,
            String paymentUrl
    ) {
        if (booking.getPhone() == null || booking.getPhone().isBlank()) {
            log.warn("Client phone is missing for booking {}. Skipping WhatsApp payment link.", booking.getId());
            return false;
        }

        String formattedAmount = String.format("%,d", amountInr != null ? amountInr : 0);

        // 1. Try sending via pre-approved WhatsApp Utility Template ({{1}}=Name, {{2}}=Plan, {{3}}=Amount, {{4}}=URL)
        boolean sent = sendTemplate(
                booking.getPhone(),
                clientPlanPaymentLinkTemplateName,
                List.of(
                        booking.getName(),
                        planName,
                        formattedAmount,
                        paymentUrl
                )
        );

        if (sent) {
            return true;
        }

        log.warn("Template '{}' failed for client {}, falling back to direct text message",
                clientPlanPaymentLinkTemplateName, booking.getPhone());

        // 2. Fallback to direct text message (delivers if 24-hr customer service window is open)
        String fallbackText = String.format(
                "🥗 *Nutrition with Ruchika — Custom Consultation Plan*\n\n" +
                "Hi *%s*,\n\n" +
                "Following up on our consultation, here are the details for your personalized *%s* plan:\n\n" +
                "📋 *Plan:* %s\n" +
                "💰 *Amount:* ₹%s\n" +
                "🔗 *Secure Payment Link:*\n%s\n\n" +
                "💳 *Payment Options:* UPI (Google Pay, PhonePe, Paytm), Net Banking, Cards.\n\n" +
                "Once your payment is completed, your plan will be activated immediately and you will receive your diet chart and routine guidelines! ✨\n\n" +
                "If you have any questions, feel free to reply directly to this message.\n\n" +
                "Warm regards,\n*Dt. Ruchika Dabare*",
                booking.getName(),
                planName,
                planName,
                formattedAmount,
                paymentUrl
        );

        return sendTextMessage(booking.getPhone(), fallbackText);
    }

    /**
     * Sends website contact form inquiry alert to the dietitian/admin.
     * Uses approved Utility template ('admin_contact_inquiry') so alerts deliver 24/7.
     */
    public boolean sendAdminContactInquiry(String name, String phone, String email, String concern, String messageText) {
        if (adminPhone == null || adminPhone.isBlank()) {
            log.warn("Admin WhatsApp phone number (whatsapp.api.admin-phone) not configured. Skipping contact inquiry alert.");
            return false;
        }

        // 1. Try sending via pre-approved WhatsApp Utility Template
        boolean sent = sendTemplate(
                adminPhone,
                adminContactInquiryTemplateName,
                List.of(
                        name != null && !name.isBlank() ? name : "Website Visitor",
                        phone != null && !phone.isBlank() ? phone : "N/A",
                        email != null && !email.isBlank() ? email : "N/A",
                        concern != null && !concern.isBlank() ? concern : "General Consultation",
                        messageText != null && !messageText.isBlank() ? messageText : "None"
                )
        );

        if (sent) {
            return true;
        }

        log.warn("Template '{}' failed for admin, falling back to direct text message", adminContactInquiryTemplateName);

        String fallbackText = String.format(
                "📩 *New Website Contact Inquiry!*\n\n" +
                "👤 *Name:* %s\n" +
                "📞 *Phone:* %s\n" +
                "📧 *Email:* %s\n" +
                "🎯 *Concern:* %s\n" +
                "💬 *Message:* %s",
                name, phone, email, concern, messageText
        );
        return sendAdminTextMessage(fallbackText);
    }

    /**
     * Sends payment receipt/confirmation to Client after their consultation plan payment succeeds.
     * Uses approved Utility template ('client_plan_payment_success').
     */
    public boolean sendClientPaymentSuccess(ConsultationBooking booking, ConsultationPlanPayment payment) {
        if (booking.getPhone() == null || booking.getPhone().isBlank()) {
            log.warn("Client phone is missing for booking {}. Skipping WhatsApp payment receipt.", booking.getId());
            return false;
        }

        String formattedAmount = String.format("%,d", payment.getAmountInr() != null ? payment.getAmountInr() : 0);
        String paymentRef = payment.getRazorpayPaymentId() != null ? payment.getRazorpayPaymentId() : "PAID";

        // 1. Try sending via pre-approved WhatsApp Utility Template ({{1}}=Name, {{2}}=Plan, {{3}}=Amount, {{4}}=PaymentRef)
        boolean sent = sendTemplate(
                booking.getPhone(),
                clientPlanPaymentSuccessTemplateName,
                List.of(
                        booking.getName(),
                        payment.getPlanNameSnapshot(),
                        formattedAmount,
                        paymentRef
                )
        );

        if (sent) {
            return true;
        }

        log.warn("Template '{}' failed for client {}, falling back to direct text message",
                clientPlanPaymentSuccessTemplateName, booking.getPhone());

        String fallbackText = String.format(
                "🎉 *Payment Received! — Nutrition with Ruchika*\n\n" +
                "Hi *%s*,\n\n" +
                "Thank you for enrolling in the *%s* plan!\n\n" +
                "💰 *Amount Paid:* ₹%s\n" +
                "🔖 *Payment Reference:* %s\n\n" +
                "Dt. Ruchika Dabare has received your enrollment and will prepare your personalized diet guidelines and reach out to you shortly to begin your program! ✨\n\n" +
                "Warm regards,\n*Dt. Ruchika Dabare*",
                booking.getName(),
                payment.getPlanNameSnapshot(),
                formattedAmount,
                paymentRef
        );
        return sendTextMessage(booking.getPhone(), fallbackText);
    }

    /**
     * Sends payment received alert to Dietitian/Admin after client completes plan payment.
     * Uses approved Utility template ('admin_plan_payment_received').
     */
    public boolean sendAdminPaymentReceived(ConsultationBooking booking, ConsultationPlanPayment payment) {
        if (adminPhone == null || adminPhone.isBlank()) {
            log.warn("Admin WhatsApp phone number (whatsapp.api.admin-phone) not configured. Skipping payment alert.");
            return false;
        }

        String formattedAmount = String.format("%,d", payment.getAmountInr() != null ? payment.getAmountInr() : 0);
        String clientPhone = booking.getPhone() != null ? booking.getPhone() : "N/A";
        String paymentRef = payment.getRazorpayPaymentId() != null ? payment.getRazorpayPaymentId() : "CONFIRMED";

        // 1. Try sending via pre-approved WhatsApp Utility Template ({{1}}=Name, {{2}}=Plan, {{3}}=Amount, {{4}}=Phone, {{5}}=PaymentRef)
        boolean sent = sendTemplate(
                adminPhone,
                adminPlanPaymentReceivedTemplateName,
                List.of(
                        booking.getName(),
                        payment.getPlanNameSnapshot(),
                        formattedAmount,
                        clientPhone,
                        paymentRef
                )
        );

        if (sent) {
            return true;
        }

        log.warn("Template '{}' failed for admin, falling back to direct text message", adminPlanPaymentReceivedTemplateName);

        String fallbackText = String.format(
                "💰 *New Consultation Plan Payment Received!*\n\n" +
                "👤 *Client:* %s\n" +
                "📋 *Plan:* %s\n" +
                "💵 *Amount:* ₹%s\n" +
                "📞 *Client Phone:* %s\n" +
                "🔖 *Payment ID:* %s\n\n" +
                "The client payment has been confirmed. Please prepare their diet plan.",
                booking.getName(),
                payment.getPlanNameSnapshot(),
                formattedAmount,
                clientPhone,
                paymentRef
        );
        return sendAdminTextMessage(fallbackText);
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
     * Notifies Dietitian (Admin) when an appointment confirmation has been sent to client.
     * Uses approved WhatsApp Template (default: 'admin_booking_alert') so messages deliver 24/7/365
     * outside the 24-hour customer service window without being blocked by Meta.
     * If the template call fails (e.g. template not yet approved), gracefully falls back to interactive message.
     */
    public boolean sendAdminBookingNotification(ConsultationBooking booking) {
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

        String timeFormatted = booking.getSlotStartTime().format(DateTimeFormatter.ofPattern("h:mm a"));
        String dateFormatted = booking.getBookingDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"));
        String clientPhone = (booking.getPhone() != null && !booking.getPhone().isBlank()) ? booking.getPhone() : "N/A";
        String goal = (booking.getGoal() != null && !booking.getGoal().isBlank()) ? booking.getGoal() : "General Consultation";
        String meetingLink = (booking.getMeetingLink() != null && !booking.getMeetingLink().isBlank()) ? booking.getMeetingLink() : "Pending";

        // Template components: {{1}} name, {{2}} time & date, {{3}} client phone, {{4}} goal, {{5}} meeting link
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", phone,
                "type", "template",
                "template", Map.of(
                        "name", adminConfirmationTemplateName,
                        "language", Map.of("code", templateLanguage),
                        "components", new Object[]{
                                Map.of(
                                        "type", "body",
                                        "parameters", new Object[]{
                                                Map.of("type", "text", "text", booking.getName()),
                                                Map.of("type", "text", "text", timeFormatted + " on " + dateFormatted),
                                                Map.of("type", "text", "text", clientPhone),
                                                Map.of("type", "text", "text", goal),
                                                Map.of("type", "text", "text", meetingLink)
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
            log.info("Sending WhatsApp template '{}' to admin: {}", adminConfirmationTemplateName, phone);

            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("WhatsApp admin booking alert template sent successfully to {} for booking {}", phone, booking.getId());
                return true;
            } else {
                log.warn("WhatsApp API returned non-success response for admin template: {}, falling back", response.getBody());
                return sendAdminBookingFallback(booking);
            }
        } catch (Exception e) {
            log.warn("Failed to send WhatsApp template '{}' to admin ({}): {}. Falling back to interactive buttons.",
                    adminConfirmationTemplateName, phone, e.getMessage());
            return sendAdminBookingFallback(booking);
        }
    }

    private boolean sendAdminBookingFallback(ConsultationBooking booking) {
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
     * 1-hour reminder for Dietitian (Admin) to join the consultation meeting.
     * Tries template 'admin_meeting_reminder'. If not yet created/approved, falls back gracefully.
     */
    public boolean sendAdminMeetingReminder(ConsultationBooking booking) {
        if (adminPhone == null || adminPhone.isBlank()) {
            log.warn("Admin WhatsApp phone number (whatsapp.api.admin-phone) not configured. Skipping admin reminder.");
            return false;
        }

        if (apiToken == null || apiToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank()) {
            log.warn("WhatsApp API credentials not configured. Skipping admin reminder.");
            return false;
        }

        String phone = adminPhone.replaceAll("\\D", "");
        if (phone.length() == 10) {
            phone = "91" + phone;
        }

        String timeFormatted = booking.getSlotStartTime().format(DateTimeFormatter.ofPattern("h:mm a"));
        String dateFormatted = booking.getBookingDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"));
        String clientPhone = (booking.getPhone() != null && !booking.getPhone().isBlank()) ? booking.getPhone() : "N/A";
        String meetingLink = (booking.getMeetingLink() != null && !booking.getMeetingLink().isBlank()) ? booking.getMeetingLink() : "Pending";

        // Template components: {{1}} name, {{2}} time & date, {{3}} client phone, {{4}} meeting link
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", phone,
                "type", "template",
                "template", Map.of(
                        "name", adminReminderTemplateName,
                        "language", Map.of("code", templateLanguage),
                        "components", new Object[]{
                                Map.of(
                                        "type", "body",
                                        "parameters", new Object[]{
                                                Map.of("type", "text", "text", booking.getName()),
                                                Map.of("type", "text", "text", timeFormatted + " on " + dateFormatted),
                                                Map.of("type", "text", "text", clientPhone),
                                                Map.of("type", "text", "text", meetingLink)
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
            log.info("Sending WhatsApp template '{}' to admin: {}", adminReminderTemplateName, phone);

            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("WhatsApp admin reminder template sent successfully to {} for booking {}", phone, booking.getId());
                return true;
            } else {
                log.warn("WhatsApp API returned non-success response for admin reminder template: {}, falling back", response.getBody());
                return sendAdminMeetingReminderFallback(booking);
            }
        } catch (Exception e) {
            log.warn("Failed to send WhatsApp template '{}' to admin ({}): {}. Falling back to interactive buttons.",
                    adminReminderTemplateName, phone, e.getMessage());
            return sendAdminMeetingReminderFallback(booking);
        }
    }

    private boolean sendAdminMeetingReminderFallback(ConsultationBooking booking) {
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

