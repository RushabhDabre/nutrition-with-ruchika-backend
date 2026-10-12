package com.dietitian.service.contactservice;

import com.dietitian.dto.ContactMessageRequest;
import com.dietitian.models.notificationmodels.Notification;
import com.dietitian.models.notificationmodels.NotificationType;
import com.dietitian.repository.notificationrepository.NotificationRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class ContactService {

    private static final Logger log = LoggerFactory.getLogger(ContactService.class);

    private final JavaMailSender mailSender;
    private final NotificationRepository notificationRepository;

    @Value("${app.email-from}")
    private String emailFrom;

    @Value("${app.admin-notification-email}")
    private String adminEmail;

    public ContactService(JavaMailSender mailSender, NotificationRepository notificationRepository) {
        this.mailSender = mailSender;
        this.notificationRepository = notificationRepository;
    }

    public void handleInquiry(ContactMessageRequest request) {
        // 1. Send Email Notification to Admin
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(emailFrom);
            helper.setTo(adminEmail);
            helper.setReplyTo(request.getEmail().trim());
            helper.setSubject("New Consultation Inquiry from " + request.getName().trim());

            String timeStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a"));

            String html = """
                <!DOCTYPE html>
                <html>
                <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;">
                    <div style="background: linear-gradient(135deg, #10b981, #059669); padding: 20px; border-radius: 12px 12px 0 0; color: white; text-align: center;">
                        <h2 style="margin: 0;">New Consultation Inquiry</h2>
                        <p style="margin: 5px 0 0 0; opacity: 0.9;">Nutrition with Ruchika Website</p>
                    </div>
                    <div style="border: 1px solid #e2e8f0; border-top: none; padding: 25px; border-radius: 0 0 12px 12px; background: #ffffff;">
                        <p style="margin-top: 0;">You have received a new consultation inquiry from your website:</p>
                        
                        <table style="width: 100%; border-collapse: collapse; margin: 20px 0;">
                            <tr>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7; font-weight: bold; width: 140px; color: #4a5568;">Name:</td>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7;">%s</td>
                            </tr>
                            <tr>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7; font-weight: bold; color: #4a5568;">WhatsApp / Phone:</td>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7;"><a href="tel:%s" style="color: #10b981; text-decoration: none;">%s</a></td>
                            </tr>
                            <tr>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7; font-weight: bold; color: #4a5568;">Email:</td>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7;"><a href="mailto:%s" style="color: #10b981; text-decoration: none;">%s</a></td>
                            </tr>
                            <tr>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7; font-weight: bold; color: #4a5568;">Health Concern:</td>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7;">%s</td>
                            </tr>
                            <tr>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7; font-weight: bold; color: #4a5568;">Received At:</td>
                                <td style="padding: 10px; border-bottom: 1px solid #edf2f7;">%s</td>
                            </tr>
                        </table>

                        <div style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 15px; margin: 20px 0;">
                            <strong style="display: block; margin-bottom: 8px; color: #4a5568;">Message / Notes:</strong>
                            <p style="margin: 0; white-space: pre-wrap; color: #2d3748;">%s</p>
                        </div>

                        <div style="text-align: center; margin-top: 25px;">
                            <a href="https://wa.me/91%s" style="display: inline-block; background: #25D366; color: white; padding: 12px 24px; border-radius: 25px; text-decoration: none; font-weight: bold;">
                                Chat with Client on WhatsApp
                            </a>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(
                    request.getName().trim(),
                    request.getPhone().trim(),
                    request.getPhone().trim(),
                    request.getEmail().trim(),
                    request.getEmail().trim(),
                    request.getConcern() != null && !request.getConcern().isBlank() ? request.getConcern().trim() : "General Consultation",
                    timeStr,
                    request.getMessage() != null && !request.getMessage().isBlank() ? request.getMessage().trim() : "No message provided.",
                    request.getPhone().trim().replaceAll("[^0-9]", "")
            );

            helper.setText(html, true);
            mailSender.send(message);
            log.info("Contact inquiry email sent to admin for client: {}", request.getName());
        } catch (Exception ex) {
            log.error("Failed to send contact inquiry email: {}", ex.getMessage(), ex);
        }

        // 2. Create In-App Notification
        try {
            Notification notification = new Notification();
            notification.setType(NotificationType.BOOKING_REMINDER);
            notification.setTitle("New Inquiry: " + request.getName().trim());
            notification.setMessage("Concern: " + (request.getConcern() != null ? request.getConcern().trim() : "General") +
                    " | Phone: " + request.getPhone().trim() + " | Email: " + request.getEmail().trim());
            notification.setIsRead(false);
            notification.setDedupeKey("contact_" + UUID.randomUUID());
            notificationRepository.save(notification);
        } catch (Exception ex) {
            log.error("Failed to save contact inquiry notification: {}", ex.getMessage());
        }
    }
}
