package com.dietitian.service.consultationservice;

import com.dietitian.dto.CreateOrderResponse;
import com.dietitian.dto.EnrollProgramRequest;
import com.dietitian.dto.VerifyPaymentRequest;
import com.dietitian.models.consultationmodels.ConsultationPlan;
import com.dietitian.models.consultationmodels.ProgramPurchase;
import com.dietitian.repository.consultationrepository.ConsultationPlanRepository;
import com.dietitian.repository.consultationrepository.ProgramPurchaseRepository;
import com.dietitian.service.bookingservice.RazorpayService;
import com.razorpay.Order;
import com.razorpay.RazorpayException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class ProgramPurchaseService {

    private static final Logger log = LoggerFactory.getLogger(ProgramPurchaseService.class);

    private final ConsultationPlanRepository planRepository;
    private final com.dietitian.repository.contentrepository.BannerRepository bannerRepository;
    private final ProgramPurchaseRepository purchaseRepository;
    private final RazorpayService razorpayService;
    private final JavaMailSender mailSender;

    @Value("${app.email-from}")
    private String emailFrom;

    @Value("${app.admin-notification-email}")
    private String adminEmail;

    public ProgramPurchaseService(
            ConsultationPlanRepository planRepository,
            com.dietitian.repository.contentrepository.BannerRepository bannerRepository,
            ProgramPurchaseRepository purchaseRepository,
            RazorpayService razorpayService,
            JavaMailSender mailSender) {
        this.planRepository = planRepository;
        this.bannerRepository = bannerRepository;
        this.purchaseRepository = purchaseRepository;
        this.razorpayService = razorpayService;
        this.mailSender = mailSender;
    }

    public List<ConsultationPlan> getActivePrograms() {
        return planRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc();
    }

    @Transactional
    public CreateOrderResponse createProgramOrder(EnrollProgramRequest request) {
        String finalPlanName;
        int finalPriceInr;
        ConsultationPlan plan = null;

        if (request.getPlanId() != null) {
            plan = planRepository.findById(request.getPlanId()).orElse(null);
            if (plan != null) {
                finalPlanName = plan.getName();
                finalPriceInr = plan.getPriceInr();
            } else {
                finalPlanName = request.getPlanName() != null ? request.getPlanName() : "Special Festive Plan";
                finalPriceInr = request.getAmountInr() != null ? request.getAmountInr() : 999;
            }
        } else if (request.getBannerId() != null) {
            var bannerOpt = bannerRepository.findById(request.getBannerId());
            if (bannerOpt.isPresent()) {
                var banner = bannerOpt.get();
                finalPlanName = banner.getTitle();
                finalPriceInr = banner.getPriceInr() != null ? banner.getPriceInr() : (request.getAmountInr() != null ? request.getAmountInr() : 999);
            } else {
                finalPlanName = request.getPlanName() != null ? request.getPlanName() : "Special Offer Plan";
                finalPriceInr = request.getAmountInr() != null ? request.getAmountInr() : 999;
            }
        } else {
            finalPlanName = request.getPlanName() != null && !request.getPlanName().isBlank()
                    ? request.getPlanName()
                    : "Special Festive Offer";
            finalPriceInr = request.getAmountInr() != null && request.getAmountInr() > 0
                    ? request.getAmountInr()
                    : 999;
        }

        ProgramPurchase purchase = new ProgramPurchase();
        purchase.setPlan(plan);
        purchase.setPlanName(finalPlanName);
        purchase.setAmountPaidInr(finalPriceInr);
        purchase.setClientName(request.getName().trim());
        purchase.setClientPhone(request.getPhone().trim());
        purchase.setClientEmail(request.getEmail().trim().toLowerCase());
        purchase.setClientCity(request.getCity() != null ? request.getCity().trim() : "");
        purchase.setNotes(request.getNotes() != null ? request.getNotes().trim() : "");
        purchase.setStatus(ProgramPurchase.ProgramPurchaseStatus.PENDING);

        purchase = purchaseRepository.save(purchase);

        try {
            Order order = razorpayService.createOrder("prog_" + purchase.getId(), finalPriceInr);
            String orderId = order.get("id");

            purchase.setRazorpayOrderId(orderId);
            purchaseRepository.save(purchase);

            return new CreateOrderResponse(
                    orderId,
                    Long.parseLong(order.get("amount").toString()),
                    order.get("currency"),
                    razorpayService.getKeyId()
            );
        } catch (RazorpayException e) {
            purchase.setStatus(ProgramPurchase.ProgramPurchaseStatus.CANCELLED);
            purchaseRepository.save(purchase);
            log.error("Failed to create Razorpay order for program enrollment. purchaseId={}", purchase.getId(), e);
            throw new RuntimeException("Could not create payment order. Please try again.", e);
        }
    }

    @Transactional
    public ProgramPurchase verifyProgramPayment(VerifyPaymentRequest request) {
        boolean valid = razorpayService.verifySignature(
                request.getRazorpayOrderId(),
                request.getRazorpayPaymentId(),
                request.getRazorpaySignature()
        );

        if (!valid) {
            log.warn("Program payment signature mismatch orderId={}", request.getRazorpayOrderId());
            throw new SecurityException("Payment verification failed. Signature mismatch.");
        }

        ProgramPurchase purchase = purchaseRepository.findByRazorpayOrderId(request.getRazorpayOrderId())
                .orElseThrow(() -> new NoSuchElementException("Program order not found for orderId: " + request.getRazorpayOrderId()));

        if (purchase.getStatus() == ProgramPurchase.ProgramPurchaseStatus.PAID) {
            return purchase;
        }

        purchase.setStatus(ProgramPurchase.ProgramPurchaseStatus.PAID);
        purchase.setRazorpayPaymentId(request.getRazorpayPaymentId());
        purchase.setPaidAt(LocalDateTime.now());
        purchaseRepository.save(purchase);

        log.info("Program payment verified successfully purchaseId={} plan={} client={}",
                purchase.getId(), purchase.getPlanName(), purchase.getClientName());

        // Send confirmation emails asynchronously / safely
        sendEnrollmentConfirmationEmails(purchase);

        return purchase;
    }

    public List<ProgramPurchase> getAllPurchases() {
        return purchaseRepository.findAllByOrderByCreatedAtDesc();
    }

    private void sendEnrollmentConfirmationEmails(ProgramPurchase purchase) {
        try {
            // 1. Send confirmation to client
            MimeMessage clientMsg = mailSender.createMimeMessage();
            MimeMessageHelper clientHelper = new MimeMessageHelper(clientMsg, "utf-8");
            clientHelper.setFrom(emailFrom);
            clientHelper.setTo(purchase.getClientEmail());
            clientHelper.setSubject("Welcome to " + purchase.getPlanName() + " Offer! | Nutrition with Ruchika");
            clientHelper.setText(
                    "<div style='font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto;'>"
                            + "<h2 style='color: #6366f1;'>Welcome, " + purchase.getClientName() + "!</h2>"
                            + "<p>Thank you for enrolling in the <strong>" + purchase.getPlanName() + "</strong>. We have received your payment of <strong>₹" + purchase.getAmountPaidInr() + "</strong>.</p>"
                            + "<p><strong>What happens next?</strong><br/>"
                            + "We will reach out to you via WhatsApp at <strong>" + purchase.getClientPhone() + "</strong> within 24 hours to begin your plan and share your customized dietary guidelines.</p>"
                            + "<div style='background: #f8fafc; padding: 15px; border-radius: 8px; margin: 20px 0; border: 1px solid #e2e8f0;'>"
                            + "<p style='margin: 0;'><strong>Order Details:</strong></p>"
                            + "<p style='margin: 5px 0;'>Plan: " + purchase.getPlanName() + "</p>"
                            + "<p style='margin: 5px 0;'>Amount Paid: ₹" + purchase.getAmountPaidInr() + "</p>"
                            + "<p style='margin: 5px 0;'>Payment ID: " + purchase.getRazorpayPaymentId() + "</p>"
                            + "</div>"
                            + "<p style='color: #64748b; font-size: 0.9em;'>Warm regards,<br/><strong>Nutrition with Ruchika</strong></p>"
                            + "</div>",
                    true
            );
            mailSender.send(clientMsg);
        } catch (Exception e) {
            log.error("Failed to send program client email purchaseId={}", purchase.getId(), e);
        }

        try {
            // 2. Send notification to admin (Ruchika)
            MimeMessage adminMsg = mailSender.createMimeMessage();
            MimeMessageHelper adminHelper = new MimeMessageHelper(adminMsg, "utf-8");
            adminHelper.setFrom(emailFrom);
            adminHelper.setTo(adminEmail);
            adminHelper.setSubject("🎉 New Program Enrollment: " + purchase.getPlanName() + " (" + purchase.getClientName() + ")");
            adminHelper.setText(
                    "<div style='font-family: Arial, sans-serif; line-height: 1.6; color: #333;'>"
                            + "<h2 style='color: #10b981;'>New Program Payment Received!</h2>"
                            + "<p><strong>Client:</strong> " + purchase.getClientName() + "</p>"
                            + "<p><strong>Plan:</strong> " + purchase.getPlanName() + " (₹" + purchase.getAmountPaidInr() + ")</p>"
                            + "<p><strong>WhatsApp Phone:</strong> " + purchase.getClientPhone() + "</p>"
                            + "<p><strong>Email:</strong> " + purchase.getClientEmail() + "</p>"
                            + "<p><strong>City:</strong> " + (purchase.getClientCity() != null ? purchase.getClientCity() : "N/A") + "</p>"
                            + "<p><strong>Notes / Goals:</strong> " + (purchase.getNotes() != null ? purchase.getNotes() : "None") + "</p>"
                            + "<p><strong>Payment ID:</strong> " + purchase.getRazorpayPaymentId() + "</p>"
                            + "</div>",
                    true
            );
            mailSender.send(adminMsg);
        } catch (Exception e) {
            log.error("Failed to send program admin notification purchaseId={}", purchase.getId(), e);
        }
    }
}
