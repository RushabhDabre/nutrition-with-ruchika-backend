package com.dietitian.service.contactservice;

import com.dietitian.dto.ContactMessageRequest;
import com.dietitian.models.contactmodels.ContactInquiry;
import com.dietitian.models.notificationmodels.Notification;
import com.dietitian.models.notificationmodels.NotificationType;
import com.dietitian.repository.contactrepository.ContactInquiryRepository;
import com.dietitian.repository.notificationrepository.NotificationRepository;
import com.dietitian.service.notificationservice.WhatsAppService;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class ContactService {

    private static final Logger log = LoggerFactory.getLogger(ContactService.class);

    private final JavaMailSender mailSender;
    private final NotificationRepository notificationRepository;
    private final WhatsAppService whatsAppService;
    private final ContactInquiryRepository contactInquiryRepository;

    @Value("${app.email-from}")
    private String emailFrom;

    @Value("${app.admin-notification-email}")
    private String adminEmail;

    public ContactService(
            JavaMailSender mailSender,
            NotificationRepository notificationRepository,
            WhatsAppService whatsAppService,
            ContactInquiryRepository contactInquiryRepository
    ) {
        this.mailSender = mailSender;
        this.notificationRepository = notificationRepository;
        this.whatsAppService = whatsAppService;
        this.contactInquiryRepository = contactInquiryRepository;
    }

    public List<ContactInquiry> getAllInquiries() {
        return contactInquiryRepository.findAllByOrderByCreatedAtDesc();
    }

    public void handleInquiry(ContactMessageRequest request) {
        // 0. Persist inquiry entity in database
        ContactInquiry inquiry = new ContactInquiry();
        inquiry.setName(request.getName().trim());
        inquiry.setPhone(request.getPhone().trim());
        inquiry.setEmail(request.getEmail() != null ? request.getEmail().trim() : null);
        inquiry.setConcern(request.getConcern() != null && !request.getConcern().isBlank() ? request.getConcern().trim() : "General Consultation");
        inquiry.setMessage(request.getMessage() != null && !request.getMessage().isBlank() ? request.getMessage().trim() : null);
        inquiry.setStatus("NEW");
        try {
            inquiry = contactInquiryRepository.save(inquiry);
        } catch (Exception ex) {
            log.error("Failed to persist ContactInquiry entity: {}", ex.getMessage());
        }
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

        // 2. Send Auto-Reply Acknowledgement Email to Client
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            try {
                MimeMessage ackMessage = mailSender.createMimeMessage();
                MimeMessageHelper ackHelper = new MimeMessageHelper(ackMessage, true, "UTF-8");

                ackHelper.setFrom(emailFrom);
                ackHelper.setTo(request.getEmail().trim());
                ackHelper.setSubject("Thank you for reaching out to Nutrition with Ruchika!");

                String concernText = (request.getConcern() != null && !request.getConcern().isBlank())
                        ? request.getConcern().trim()
                        : "General Nutrition Consultation";

                String clientHtml = """
                    <!DOCTYPE html>
                    <html>
                    <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;">
                        <div style="background: linear-gradient(135deg, #10b981, #059669); padding: 24px; border-radius: 12px 12px 0 0; color: white; text-align: center;">
                            <h2 style="margin: 0; font-size: 22px;">Thank You for Getting in Touch!</h2>
                            <p style="margin: 6px 0 0 0; opacity: 0.95;">Nutrition with Ruchika</p>
                        </div>
                        <div style="border: 1px solid #e2e8f0; border-top: none; padding: 25px; border-radius: 0 0 12px 12px; background: #ffffff;">
                            <p>Hi <strong>%s</strong>,</p>
                            <p>Thank you for reaching out to us regarding <strong>%s</strong>. We have received your inquiry and Dt. Ruchika Dabare will review your details shortly.</p>
                            <p>We typically respond within a few hours on WhatsApp or phone (<strong>%s</strong>).</p>
                            
                            <div style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 15px; margin: 20px 0;">
                                <p style="margin: 0; font-weight: bold; color: #4a5568;">Your Message Summary:</p>
                                <p style="margin: 8px 0 0 0; color: #64748b; font-style: italic;">"%s"</p>
                            </div>

                            <p>If you'd like to book an appointment directly, you can also view our live calendar on our website:</p>
                            <div style="text-align: center; margin: 25px 0;">
                                <a href="https://nutritionwithruchika.com" style="display: inline-block; background: #10b981; color: white; padding: 12px 28px; border-radius: 25px; text-decoration: none; font-weight: bold;">
                                    View Available Slots
                                </a>
                            </div>

                            <p style="margin-top: 30px; font-size: 13px; color: #94a3b8; text-align: center;">
                                Nutrition with Ruchika • Clinical Nutritionist & Dietitian<br/>
                                Pune, Maharashtra • +91 80804 85411
                            </p>
                        </div>
                    </body>
                    </html>
                    """.formatted(
                        request.getName().trim(),
                        concernText,
                        request.getPhone().trim(),
                        request.getMessage() != null && !request.getMessage().isBlank() ? request.getMessage().trim() : "General Consultation"
                );

                ackHelper.setText(clientHtml, true);
                mailSender.send(ackMessage);
                log.info("Contact acknowledgement email sent to client: {}", request.getEmail());
            } catch (Exception ex) {
                log.error("Failed to send client acknowledgement email: {}", ex.getMessage());
            }
        }

        // 3. Send WhatsApp Alert to Admin (Uses Utility Template with automatic text fallback)
        try {
            boolean waSent = whatsAppService.sendAdminContactInquiry(
                    request.getName().trim(),
                    request.getPhone().trim(),
                    request.getEmail() != null ? request.getEmail().trim() : "N/A",
                    request.getConcern() != null && !request.getConcern().isBlank() ? request.getConcern().trim() : "General Consultation",
                    request.getMessage() != null && !request.getMessage().isBlank() ? request.getMessage().trim() : "N/A"
            );
            if (waSent && inquiry.getId() != null) {
                inquiry.setWhatsappAlertSent(true);
                contactInquiryRepository.save(inquiry);
            }
        } catch (Exception ex) {
            log.warn("Failed to send contact inquiry WhatsApp alert to admin: {}", ex.getMessage());
        }

        // 4. Create In-App Notification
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
