package com.dietitian.service.bookingservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.service.notificationservice.CalendarService;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

@Service
public class BookingEmailService {

    private static final Logger log = LoggerFactory.getLogger(BookingEmailService.class);

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy");

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("h:mm a");

    private final JavaMailSender mailSender;
    private final CalendarService calendarService;

    @Value("${app.email-from}")
    private String emailFrom;

    @Value("${app.admin-notification-email}")
    private String adminEmail;

    public BookingEmailService(
            JavaMailSender mailSender,
            CalendarService calendarService
    ) {
        this.mailSender = mailSender;
        this.calendarService = calendarService;
    }

    /**
     * Example:
     * Monday, 15 January 2026, 9:00 AM - 10:00 AM
     */
    private String formatSlot(ConsultationBooking booking) {
        LocalTime end = booking.getSlotStartTime().plusHours(1);

        return booking.getBookingDate().format(DATE_FMT)
                + ", "
                + booking.getSlotStartTime().format(TIME_FMT)
                + " - "
                + end.format(TIME_FMT);
    }

    /**
     * Sends the client confirmation email with the calendar invitation attached.
     */
    public boolean sendClientConfirmation(
            ConsultationBooking booking
    ) {

        String html = """
            <div style="font-family:'Segoe UI',Arial,sans-serif;max-width:560px;margin:0 auto;color:#1e293b;">

              <div style="background:linear-gradient(135deg,#6366f1 0%%,#ec4899 100%%);padding:32px;border-radius:14px 14px 0 0;text-align:center;">
                <h1 style="color:#fff;margin:0;font-size:22px;">
                  Consultation Confirmed! 🎉
                </h1>
              </div>

              <div style="border:1px solid #e2e8f0;border-top:none;padding:32px;border-radius:0 0 14px 14px;">

                <p>Hi %s,</p>

                <p>
                  Thank you for booking a consultation with
                  <strong>Nutrition with Ruchika</strong>.
                  Your payment of ₹%d has been received and your appointment is confirmed.
                </p>

                <table style="width:100%%;border-collapse:collapse;margin:24px 0;">

                  <tr>
                    <td style="padding:8px 0;color:#64748b;">
                      Appointment
                    </td>
                    <td style="padding:8px 0;font-weight:600;">
                      %s
                    </td>
                  </tr>

                  <tr>
                    <td style="padding:8px 0;color:#64748b;">
                      Goal
                    </td>
                    <td style="padding:8px 0;font-weight:600;">
                      %s
                    </td>
                  </tr>

                  <tr>
                    <td style="padding:8px 0;color:#64748b;">
                      Booking ID
                    </td>
                    <td style="padding:8px 0;font-weight:600;">
                      %s
                    </td>
                  </tr>

                  <tr>
                    <td style="padding:8px 0;color:#64748b;">
                      Amount Paid
                    </td>
                    <td style="padding:8px 0;font-weight:600;">
                      ₹%d
                    </td>
                  </tr>

                </table>

                <div style="background:#f5f6ff;border:2px solid #6366f1;border-radius:10px;padding:20px;text-align:center;margin:24px 0;">

                  <p style="margin:0 0 8px;color:#64748b;font-size:13px;">
                    YOUR MEETING LINK
                  </p>

                  <a
                    href="%s"
                    style="color:#6366f1;font-weight:700;font-size:16px;word-break:break-all;"
                  >
                    %s
                  </a>

                </div>

                <div style="background:#f8fafc;border-radius:10px;padding:18px;margin:24px 0;">

                  <p style="margin:0 0 8px;font-weight:700;">
                    📅 Add this consultation to your calendar
                  </p>

                  <p style="margin:0;color:#64748b;font-size:14px;">
                    A calendar invitation is attached to this email.
                    Open the attached <strong>consultation.ics</strong> file
                    to add the appointment to Google Calendar, Apple Calendar,
                    Outlook, or another calendar application.
                  </p>

                </div>

                <p style="font-size:14px;color:#64748b;">
                  Please join the meeting at the scheduled time using the link above.
                  If you need to reschedule, reply to this email or contact us on WhatsApp.
                </p>

                <p style="font-size:13px;color:#94a3b8;margin-top:28px;">
                  Note: This ₹%d consultation fee is fully adjustable against
                  any program you enroll in afterward.
                </p>

                <p style="margin-top:28px;">
                  Looking forward to speaking with you!<br/>
                  <strong>Ruchika</strong>
                </p>

              </div>
            </div>
            """.formatted(
                booking.getName(),
                booking.getAmountPaidInr(),
                formatSlot(booking),
                booking.getGoal(),
                booking.getId(),
                booking.getAmountPaidInr(),
                booking.getMeetingLink(),
                booking.getMeetingLink(),
                booking.getAmountPaidInr()
        );

        try {
            MimeMessage message = mailSender.createMimeMessage();

            MimeMessageHelper helper =
                    new MimeMessageHelper(
                            message,
                            true,
                            "UTF-8"
                    );

            helper.setFrom(emailFrom);
            helper.setTo(booking.getEmail());
            helper.setSubject(
                    "Your Consultation is Confirmed — Nutrition with Ruchika"
            );
            helper.setText(html, true);

            // Calendar attachment is best-effort. A calendar formatting/config
            // problem must not prevent the confirmation email itself.
            try {
                byte[] calendarData = calendarService.generateIcs(booking);
                helper.addAttachment(
                        "consultation.ics",
                        new ByteArrayResource(calendarData),
                        "text/calendar; charset=UTF-8"
                );
            } catch (Exception calendarException) {
                log.warn(
                        "Could not generate calendar attachment for bookingId={}",
                        booking.getId(),
                        calendarException
                );
            }

            mailSender.send(message);

            return true;

        } catch (Exception e) {

            // Payment is already successful and saved.
            // Email failure must not break the booking.
            log.error(
                    "Failed to send client confirmation email bookingId={} recipient={}",
                    booking.getId(),
                    booking.getEmail(),
                    e
            );

            return false;
        }
    }

    /**
     * Sends booking details to the admin.
     */
    public boolean sendAdminNotification(
            ConsultationBooking booking
    ) {

        String html = """
            <div style="font-family:Arial,sans-serif;max-width:560px;color:#1e293b;">

              <h2 style="margin-bottom:20px;">
                New Consultation Booking 🔔
              </h2>

              <table style="border-collapse:collapse;width:100%%;">

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Name
                  </td>
                  <td style="padding:6px 0;">
                    <b>%s</b>
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Age / Gender
                  </td>
                  <td style="padding:6px 0;">
                    %d / %s
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Height / Weight
                  </td>
                  <td style="padding:6px 0;">
                    %.1f cm / %.1f kg
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Goal
                  </td>
                  <td style="padding:6px 0;">
                    %s
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Phone
                  </td>
                  <td style="padding:6px 0;">
                    %s
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Email
                  </td>
                  <td style="padding:6px 0;">
                    %s
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    City
                  </td>
                  <td style="padding:6px 0;">
                    %s
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Diet type
                  </td>
                  <td style="padding:6px 0;">
                    %s
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Medication
                  </td>
                  <td style="padding:6px 0;">
                    %s
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Appointment
                  </td>
                  <td style="padding:6px 0;">
                    <b>%s</b>
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Amount Paid
                  </td>
                  <td style="padding:6px 0;">
                    ₹%d
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Payment ID
                  </td>
                  <td style="padding:6px 0;">
                    %s
                  </td>
                </tr>

                <tr>
                  <td style="padding:6px 0;color:#64748b;">
                    Meeting Link
                  </td>
                  <td style="padding:6px 0;">
                    <a href="%s">%s</a>
                  </td>
                </tr>

              </table>

            </div>
            """.formatted(
                booking.getName(),
                booking.getAge(),
                booking.getGender(),
                booking.getHeightCm(),
                booking.getWeightKg(),
                booking.getGoal(),
                booking.getPhone(),
                booking.getEmail(),
                booking.getCity(),
                booking.getDietType(),
                booking.getMedication() == null
                        ? "—"
                        : booking.getMedication(),
                formatSlot(booking),
                booking.getAmountPaidInr(),
                booking.getRazorpayPaymentId(),
                booking.getMeetingLink(),
                booking.getMeetingLink()
        );

                try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(emailFrom);
            helper.setTo(adminEmail);
            helper.setSubject(
                    "New Booking: " 
                            + booking.getName() 
                            + " (" 
                            + formatSlot(booking) 
                            + ")"
            );
            helper.setText(html, true);

            try {
                byte[] calendarData = calendarService.generateIcs(booking);
                helper.addAttachment(
                        "consultation.ics",
                        new ByteArrayResource(calendarData),
                        "text/calendar; charset=UTF-8"
                );
            } catch (Exception calendarException) {
                log.warn(
                        "Could not generate calendar attachment for admin email bookingId={}",
                        booking.getId(),
                        calendarException
                );
            }

            mailSender.send(message);
            return true;

        } catch (Exception e) {
            log.error(
                    "Failed to send admin email bookingId={} recipient={}",
                    booking.getId(),
                    adminEmail,
                    e
            );
            return false;
        }
    }

    private boolean send(java.util.UUID bookingId, String to, String subject, String html) {
        try {
            MimeMessage message =
                    mailSender.createMimeMessage();

            MimeMessageHelper helper =
                    new MimeMessageHelper(
                            message,
                            true,
                            "UTF-8"
                    );

            helper.setFrom(emailFrom);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);

            mailSender.send(message);

            return true;

        } catch (Exception e) {
            log.error("Failed to send email bookingId={} recipient={}", bookingId, to, e);
            return false;
        }
    }

    /**
     * Sends a program payment link to the client after the consultation has
     * been completed. This is deliberately separate from booking confirmation
     * so a mail failure cannot affect payment-link creation or booking state.
     */
    public boolean sendPlanPaymentLink(
            ConsultationBooking booking,
            String planName,
            int amountInr,
            String paymentLink
    ) {
        String html = """
            <div style="font-family:'Segoe UI',Arial,sans-serif;max-width:560px;margin:0 auto;color:#1e293b;">
              <div style="background:linear-gradient(135deg,#6366f1 0%%,#ec4899 100%%);padding:28px;border-radius:14px 14px 0 0;text-align:center;">
                <h1 style="color:#fff;margin:0;font-size:22px;">Your Nutrition Program is Ready</h1>
              </div>
              <div style="border:1px solid #e2e8f0;border-top:none;padding:30px;border-radius:0 0 14px 14px;">
                <p>Hi %s,</p>
                <p>Thank you for your consultation with <strong>Nutrition with Ruchika</strong>.</p>
                <p>Your selected program is:</p>
                <div style="background:#f8fafc;border-radius:10px;padding:18px;margin:18px 0;">
                  <div style="font-size:18px;font-weight:700;">%s</div>
                  <div style="font-size:16px;margin-top:6px;">₹%d</div>
                </div>
                <p style="text-align:center;margin:26px 0;">
                  <a href="%s" style="display:inline-block;background:#6366f1;color:#fff;text-decoration:none;padding:13px 24px;border-radius:8px;font-weight:700;">Pay for %s</a>
                </p>
                <p style="font-size:13px;color:#64748b;word-break:break-all;">Payment link: %s</p>
                <p style="font-size:13px;color:#94a3b8;margin-top:24px;">This link is for your selected nutrition program.</p>
                <p style="margin-top:24px;">Regards,<br/><strong>Ruchika</strong></p>
              </div>
            </div>
            """.formatted(
                booking.getName(), planName, amountInr, paymentLink, planName, paymentLink
        );

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(emailFrom);
            helper.setTo(booking.getEmail());
            helper.setSubject("Your Nutrition Program Payment Link — Nutrition with Ruchika");
            helper.setText(html, true);
            mailSender.send(message);
            return true;
        } catch (Exception e) {
            log.error(
                    "Failed to send plan payment link email bookingId={} recipient={} plan={}",
                    booking.getId(), booking.getEmail(), planName, e
            );
            return false;
        }
    }

}
