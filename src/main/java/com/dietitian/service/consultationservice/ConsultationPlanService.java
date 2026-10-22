package com.dietitian.service.consultationservice;

import com.dietitian.dto.CreateConsultationPlanRequest;
import com.dietitian.dto.PaymentLinkResponse;
import com.dietitian.models.bookingmodels.BookingStatus;
import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.bookingmodels.MeetingStatus;
import com.dietitian.models.consultationmodels.ConsultationPlan;
import com.dietitian.models.consultationmodels.ConsultationPlanPayment;
import com.dietitian.models.consultationmodels.PaymentLinkStatus;
import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import com.dietitian.repository.consultationrepository.ConsultationPlanPaymentRepository;
import com.dietitian.repository.consultationrepository.ConsultationPlanRepository;
import com.dietitian.service.bookingservice.BookingEmailService;
import com.dietitian.service.notificationservice.NotificationService;
import com.dietitian.service.notificationservice.WhatsAppService;

import jakarta.annotation.Nonnull;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class ConsultationPlanService {

    private static final Logger log = LoggerFactory.getLogger(ConsultationPlanService.class);

    private final ConsultationPlanRepository planRepository;
    private final ConsultationPlanPaymentRepository paymentRepository;
    private final ConsultationBookingRepository bookingRepository;
    private final RazorpayPaymentLinkService razorpayPaymentLinkService;
    private final BookingEmailService emailService;
    private final NotificationService notificationService;
    private final WhatsAppService whatsAppService;
    private final TransactionTemplate transactionTemplate;

    @Value("${app.payment-link.expiry-days:7}")
    private int paymentLinkExpiryDays;

    @Value("${app.time-zone:Asia/Kolkata}")
    private String appTimeZone;

    public ConsultationPlanService(
            ConsultationPlanRepository planRepository,
            ConsultationPlanPaymentRepository paymentRepository,
            ConsultationBookingRepository bookingRepository,
            RazorpayPaymentLinkService razorpayPaymentLinkService,
            BookingEmailService emailService,
            NotificationService notificationService,
            WhatsAppService whatsAppService,
            @NonNull PlatformTransactionManager transactionManager) {
        this.planRepository = planRepository;
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.razorpayPaymentLinkService = razorpayPaymentLinkService;
        this.emailService = emailService;
        this.notificationService = notificationService;
        this.whatsAppService = whatsAppService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public List<ConsultationPlan> getActivePlans() {
        return planRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc();
    }

    public ConsultationPlan createCustomPlan(CreateConsultationPlanRequest request) {
        String name = request.getName().trim();
        if (planRepository.existsByNameIgnoreCase(name)) {
            throw new IllegalStateException("A plan with this name already exists.");
        }

        Integer nextOrder = planRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc()
                .stream()
                .map(ConsultationPlan::getDisplayOrder)
                .max(Integer::compareTo)
                .orElse(0) + 1;

        ConsultationPlan plan = new ConsultationPlan();
        plan.setName(name);
        plan.setPriceInr(request.getPriceInr());
        plan.setDescription(request.getDescription().trim());
        plan.setImageUrl(blankToNull(request.getImageUrl()));
        plan.setCustomPlan(true);
        plan.setActive(true);
        plan.setDisplayOrder(nextOrder);
        return planRepository.save(plan);
    }

    public ConsultationPlan updatePlan(@NonNull UUID id, CreateConsultationPlanRequest request) {
        ConsultationPlan plan = planRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Plan not found"));
        
        String newName = request.getName().trim();
        if (!plan.getName().equalsIgnoreCase(newName) && planRepository.existsByNameIgnoreCase(newName)) {
            throw new IllegalStateException("Another plan with this name already exists.");
        }

        plan.setName(newName);
        plan.setPriceInr(request.getPriceInr());
        plan.setDescription(request.getDescription());
        plan.setImageUrl(request.getImageUrl());
        return planRepository.save(plan);
    }

    public void deletePlan(UUID id) {
        ConsultationPlan plan = planRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Plan not found"));
        plan.setActive(false);
        planRepository.save(plan);
    }

    public PaymentLinkResponse createPaymentLink(@NonNull UUID bookingId, UUID planId) {
        @Nonnull 
        LinkContext context = transactionTemplate.execute(status -> {
            ConsultationBooking booking = bookingRepository.findById(bookingId)
                    .orElseThrow(() -> new NoSuchElementException("Booking not found"));
            ConsultationPlan plan = planRepository.findByIdAndActiveTrue(planId)
                    .orElseThrow(() -> new NoSuchElementException("Plan not found"));

            validateBookingForPlanPayment(booking);

            // Razorpay reference_id is limited to 40 characters. UUID + UUID
            // would exceed that limit, so keep a deterministic 35-char key.
            String bookingPlanKey = buildPaymentReference(bookingId, planId);
            ConsultationPlanPayment existing = paymentRepository.findByBookingPlanKey(bookingPlanKey).orElse(null);
            if (existing != null) {
                if (existing.getStatus() == PaymentLinkStatus.CREATING) {
                    throw new IllegalStateException(
                            "Payment link creation is already in progress. Please try again shortly.");
                }
                if (existing.getStatus() == PaymentLinkStatus.FAILED) {
                    existing.setStatus(PaymentLinkStatus.CREATING);
                    existing.setLastReconciledAt(null);
                    paymentRepository.save(existing);
                    return LinkContext.retry(existing, booking, plan, bookingPlanKey);
                }
                return LinkContext.existing(booking, plan, existing);
            }

            ConsultationPlanPayment reservation = new ConsultationPlanPayment();
            reservation.setBookingId(bookingId);
            reservation.setPlanId(planId);
            reservation.setBookingPlanKey(bookingPlanKey);
            reservation.setPlanNameSnapshot(plan.getName());
            reservation.setAmountInr(plan.getPriceInr());
            reservation.setStatus(PaymentLinkStatus.CREATING);

            try {
                paymentRepository.saveAndFlush(reservation);
            } catch (DataIntegrityViolationException race) {
                ConsultationPlanPayment concurrent = paymentRepository.findByBookingPlanKey(bookingPlanKey)
                        .orElseThrow(() -> race);
                throw new IllegalStateException(
                        concurrent.getStatus() == PaymentLinkStatus.CREATING
                                ? "Payment link creation is already in progress. Please try again shortly."
                                : "A payment link already exists for this plan.");
            }

            return LinkContext.newLink(booking, plan, reservation, bookingPlanKey);
        });

        if (context.existingPayment() != null && !context.retry()) {
            return PaymentLinkResponse.from(context.existingPayment(), false);
        }

        long expireByEpoch = RazorpayPaymentLinkService.epochSecondsFromNow(paymentLinkExpiryDays);
        RazorpayPaymentLinkService.PaymentLinkResult link;
        try {
            link = razorpayPaymentLinkService.createPaymentLink(
                    context.bookingPlanKey(),
                    context.plan().getPriceInr(),
                    "Payment for " + context.plan().getName() + " plan - Nutrition with Ruchika",
                    context.booking().getName(),
                    context.booking().getEmail(),
                    context.booking().getPhone(),
                    expireByEpoch);
        } catch (RuntimeException ex) {
            transactionTemplate.executeWithoutResult(
                    status -> paymentRepository.findById(context.paymentReservation().getId()).ifPresent(payment -> {
                        if (payment.getStatus() == PaymentLinkStatus.CREATING) {
                            payment.setStatus(PaymentLinkStatus.FAILED);
                            paymentRepository.save(payment);
                        }
                    }));
            throw ex;
        }

        ConsultationPlanPayment saved = transactionTemplate.execute(status -> {
            ConsultationPlanPayment payment = paymentRepository.findById(context.paymentReservation().getId())
                    .orElseThrow(() -> new NoSuchElementException("Payment link reservation could not be found"));
            if (payment.getStatus() != PaymentLinkStatus.CREATING) {
                return payment;
            }
            payment.setRazorpayPaymentLinkId(link.paymentLinkId());
            payment.setRazorpayShortUrl(link.shortUrl());
            payment.setStatus(PaymentLinkStatus.CREATED);
            payment.setExpiresAt(toLocalDateTime(link.expireByEpochSeconds()));
            payment.setLastReconciledAt(LocalDateTime.now());
            return paymentRepository.save(payment);
        });

        boolean emailSent = emailService.sendPlanPaymentLink(
                context.booking(),
                context.plan().getName(),
                context.plan().getPriceInr(),
                link.shortUrl());

        boolean whatsAppSent = whatsAppService.sendClientPaymentLink(
                context.booking(),
                context.plan().getName(),
                context.plan().getPriceInr(),
                link.shortUrl());

        if (whatsAppSent) {
            saved.setWhatsappPaymentLinkSent(true);
            saved = paymentRepository.save(saved);
        }

        log.info("Plan payment link dispatched for booking {}: emailSent={}, whatsAppSent={}",
                context.booking().getId(), emailSent, whatsAppSent);

        return PaymentLinkResponse.from(saved, emailSent || whatsAppSent);
    }

    public List<ConsultationPlanPayment> getAllPayments() {
        return paymentRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<ConsultationPlanPayment> getPaymentsForBooking(UUID bookingId) {
        return paymentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId);
    }

    public void markPaymentLinkPaid(String paymentLinkId, String paymentId, long amountPaise) {
        transactionTemplate.executeWithoutResult(status -> {
            ConsultationPlanPayment payment = paymentRepository.findByRazorpayPaymentLinkId(paymentLinkId)
                    .orElseThrow(() -> new NoSuchElementException("Payment link not found"));
            markPaid(payment, paymentId, amountPaise);
        });
    }

    public void markPaymentLinkPaidManually(@NonNull UUID paymentId) {
        String linkIdToCancel = transactionTemplate.execute(status -> {
            ConsultationPlanPayment payment = paymentRepository.findById(paymentId)
                    .orElseThrow(() -> new NoSuchElementException("Payment link not found"));
            // For manual offline payments, we pass a dummy/offline ID and 0 paise (bypasses amount check).
            markPaid(payment, "OFFLINE_PAYMENT", 0L);
            return payment.getRazorpayPaymentLinkId();
        });

        // Cancel the active Razorpay payment link so client cannot pay online after paying offline
        if (linkIdToCancel != null && !linkIdToCancel.isBlank()) {
            try {
                boolean cancelled = razorpayPaymentLinkService.cancelPaymentLink(linkIdToCancel);
                if (cancelled) {
                    log.info("Cancelled Razorpay payment link {} after manual offline payment", linkIdToCancel);
                }
            } catch (Exception e) {
                log.warn("Could not cancel Razorpay payment link {} after manual payment: {}", linkIdToCancel, e.getMessage());
            }
        }
    }

    public ConsultationPlanPayment recordOfflinePayment(@NonNull UUID bookingId, @NonNull UUID planId, String paymentNotes) {
        return transactionTemplate.execute(status -> {
            ConsultationBooking booking = bookingRepository.findById(bookingId)
                    .orElseThrow(() -> new NoSuchElementException("Booking not found"));
            ConsultationPlan plan = planRepository.findByIdAndActiveTrue(planId)
                    .orElseThrow(() -> new NoSuchElementException("Plan not found"));

            if (booking.getStatus() != BookingStatus.CONFIRMED) {
                booking.setStatus(BookingStatus.CONFIRMED);
                booking.setConfirmedAt(LocalDateTime.now());
            }
            if (booking.getMeetingStatus() != MeetingStatus.MEETING_COMPLETED) {
                booking.setMeetingStatus(MeetingStatus.MEETING_COMPLETED);
                booking.setMeetingCompletedAt(LocalDateTime.now());
            }
            bookingRepository.save(booking);

            String bookingPlanKey = buildPaymentReference(bookingId, planId);
            ConsultationPlanPayment payment = paymentRepository.findByBookingPlanKey(bookingPlanKey).orElse(null);
            if (payment == null) {
                payment = new ConsultationPlanPayment();
                payment.setBookingId(bookingId);
                payment.setPlanId(planId);
                payment.setBookingPlanKey(bookingPlanKey);
                payment.setPlanNameSnapshot(plan.getName());
                payment.setAmountInr(plan.getPriceInr());
                payment.setStatus(PaymentLinkStatus.CREATING);
                payment = paymentRepository.saveAndFlush(payment);
            }

            if (payment.getStatus() == PaymentLinkStatus.PAID) {
                return payment;
            }

            // Cancel any remote Razorpay link if one was created previously
            if (payment.getRazorpayPaymentLinkId() != null && !payment.getRazorpayPaymentLinkId().isBlank()) {
                try {
                    razorpayPaymentLinkService.cancelPaymentLink(payment.getRazorpayPaymentLinkId());
                } catch (Exception ignored) {}
            }

            String ref = (paymentNotes != null && !paymentNotes.isBlank()) ? paymentNotes.trim() : "DIRECT_OFFLINE";
            markPaid(payment, ref, 0L);
            log.info("Recorded offline direct payment for booking {} plan {}: amount=INR {}", bookingId, plan.getName(), plan.getPriceInr());
            return payment;
        });
    }

    public void markPaymentLinkStatus(String paymentLinkId, PaymentLinkStatus newStatus) {
        transactionTemplate.executeWithoutResult(
                status -> paymentRepository.findByRazorpayPaymentLinkId(paymentLinkId).ifPresent(payment -> {
                    if (payment.getStatus() == PaymentLinkStatus.PAID
                            || payment.getStatus() == PaymentLinkStatus.FAILED) {
                        return;
                    }
                    if (newStatus == PaymentLinkStatus.PAID) {
                        return;
                    }
                    payment.setStatus(newStatus);
                    payment.setLastReconciledAt(LocalDateTime.now());
                    paymentRepository.save(payment);
                }));
    }

    public void reconcileCreatingPaymentLink(@NonNull UUID paymentId) {
        ConsultationPlanPayment snapshot = paymentRepository.findById(paymentId).orElse(null);
        if (snapshot == null || snapshot.getStatus() != PaymentLinkStatus.CREATING) {
            return;
        }

        RazorpayPaymentLinkService.PaymentLinkSnapshot remote;
        try {
            remote = razorpayPaymentLinkService.findPaymentLinkByReferenceId(snapshot.getBookingPlanKey());
        } catch (RuntimeException ex) {
            log.warn("CREATING payment link reconciliation failed paymentId={} referenceId={}",
                    paymentId, snapshot.getBookingPlanKey(), ex);
            return;
        }

        transactionTemplate.executeWithoutResult(status -> {
            ConsultationPlanPayment payment = paymentRepository.findById(paymentId).orElse(null);
            if (payment == null || payment.getStatus() != PaymentLinkStatus.CREATING)
                return;

            if (remote == null || remote.paymentLinkId() == null || remote.paymentLinkId().isBlank()) {
                payment.setStatus(PaymentLinkStatus.FAILED);
                payment.setLastReconciledAt(LocalDateTime.now());
                paymentRepository.save(payment);
                return;
            }

            payment.setRazorpayPaymentLinkId(remote.paymentLinkId());
            payment.setRazorpayShortUrl(remote.shortUrl());
            if (remote.expireByEpochSeconds() > 0) {
                payment.setExpiresAt(toLocalDateTime(remote.expireByEpochSeconds()));
            }
            payment.setLastReconciledAt(LocalDateTime.now());

            switch (remote.status().toLowerCase()) {
                case "paid" -> markPaid(payment, remote.paymentId(), remote.amountPaidPaise());
                case "expired" -> payment.setStatus(PaymentLinkStatus.EXPIRED);
                case "cancelled" -> payment.setStatus(PaymentLinkStatus.CANCELLED);
                default -> payment.setStatus(PaymentLinkStatus.CREATED);
            }

            paymentRepository.save(payment);
        });
    }

    public void reconcilePaymentLink(@NonNull UUID paymentId) {
        ConsultationPlanPayment snapshot = paymentRepository.findById(paymentId).orElse(null);
        if (snapshot == null || snapshot.getRazorpayPaymentLinkId() == null
                || snapshot.getStatus() != PaymentLinkStatus.CREATED) {
            return;
        }

        RazorpayPaymentLinkService.PaymentLinkSnapshot remote;
        try {
            remote = razorpayPaymentLinkService.fetchPaymentLink(snapshot.getRazorpayPaymentLinkId());
        } catch (RuntimeException ex) {
            log.warn("Payment link reconciliation failed paymentId={} razorpayLinkId={}",
                    paymentId, snapshot.getRazorpayPaymentLinkId(), ex);
            return;
        }

        transactionTemplate.executeWithoutResult(status -> {
            ConsultationPlanPayment payment = paymentRepository.findById(paymentId).orElse(null);
            if (payment == null)
                return;

            payment.setLastReconciledAt(LocalDateTime.now());
            if (remote.expireByEpochSeconds() > 0) {
                payment.setExpiresAt(toLocalDateTime(remote.expireByEpochSeconds()));
            }

            switch (remote.status().toLowerCase()) {
                case "paid" -> {
                    if (payment.getStatus() != PaymentLinkStatus.PAID) {
                        markPaid(payment, remote.paymentId(), remote.amountPaidPaise());
                    }
                }
                case "expired" -> payment.setStatus(PaymentLinkStatus.EXPIRED);
                case "cancelled" -> payment.setStatus(PaymentLinkStatus.CANCELLED);
                default -> {
                }
            }

            paymentRepository.save(payment);
        });
    }

    private void markPaid(ConsultationPlanPayment payment, String paymentId, long amountPaise) {
        long expectedPaise = payment.getAmountInr().longValue() * 100L;
        if (amountPaise > 0L && expectedPaise != amountPaise) {
            throw new IllegalStateException("Payment link amount does not match the plan amount.");
        }

        if (payment.getStatus() == PaymentLinkStatus.PAID) {
            if (payment.getRazorpayPaymentId() == null || payment.getRazorpayPaymentId().equals(paymentId)) {
                return;
            }
            throw new IllegalStateException("Payment link is already marked paid with a different payment.");
        }

        payment.setStatus(PaymentLinkStatus.PAID);
        if (paymentId != null && !paymentId.isBlank()) {
            payment.setRazorpayPaymentId(paymentId);
        }
        payment.setPaidAt(LocalDateTime.now());
        payment.setLastReconciledAt(LocalDateTime.now());
        paymentRepository.save(payment);

        // Cancel all other pending/created payment links for this same booking to prevent double/repetitive payment
        cancelOtherPaymentLinksForBooking(payment.getBookingId(), payment.getId());

        ConsultationBooking booking = bookingRepository.findById(payment.getBookingId())
                .orElseThrow(() -> new NoSuchElementException("Booking not found for payment link"));
        notificationService.createPlanPaymentReceivedNotification(booking, payment);

        // 1. Send Payment Receipt to Client via WhatsApp
        try {
            boolean receiptSent = whatsAppService.sendClientPaymentSuccess(booking, payment);
            if (receiptSent) {
                payment.setWhatsappReceiptSent(true);
                paymentRepository.save(payment);
            }
        } catch (Exception ex) {
            log.warn("Failed to dispatch WhatsApp payment receipt to client {}: {}", booking.getPhone(), ex.getMessage());
        }

        // 2. Send Payment Received Alert to Dietitian/Admin via WhatsApp
        try {
            whatsAppService.sendAdminPaymentReceived(booking, payment);
        } catch (Exception ex) {
            log.warn("Failed to dispatch WhatsApp payment alert to admin: {}", ex.getMessage());
        }
    }

    private void cancelOtherPaymentLinksForBooking(UUID bookingId, UUID currentPaymentId) {
        List<ConsultationPlanPayment> otherPayments = paymentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId);
        for (ConsultationPlanPayment other : otherPayments) {
            if (!other.getId().equals(currentPaymentId) &&
                    (other.getStatus() == PaymentLinkStatus.CREATED || other.getStatus() == PaymentLinkStatus.CREATING)) {
                try {
                    if (other.getRazorpayPaymentLinkId() != null && !other.getRazorpayPaymentLinkId().isBlank()) {
                        razorpayPaymentLinkService.cancelPaymentLink(other.getRazorpayPaymentLinkId());
                    }
                    other.setStatus(PaymentLinkStatus.CANCELLED);
                    other.setLastReconciledAt(LocalDateTime.now());
                    paymentRepository.save(other);
                    log.info("Cancelled superseded payment link {} for booking {}", other.getRazorpayPaymentLinkId(), bookingId);
                } catch (Exception e) {
                    log.warn("Could not cancel superseded payment link {}: {}", other.getRazorpayPaymentLinkId(), e.getMessage());
                }
            }
        }
    }

    private String buildPaymentReference(UUID bookingId, UUID planId) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((bookingId + ":" + planId).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(32);
            for (int i = 0; i < 16; i++) {
                hex.append(String.format("%02x", hash[i]));
            }
            return "bp_" + hex;
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Could not create payment reference.", ex);
        }
    }

    private LocalDateTime toLocalDateTime(long epochSeconds) {
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(epochSeconds), ZoneId.of(appTimeZone));
    }

    private void validateBookingForPlanPayment(ConsultationBooking booking) {
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Only confirmed bookings can receive a program payment link.");
        }
        if (booking.getMeetingStatus() != MeetingStatus.MEETING_COMPLETED) {
            throw new IllegalStateException("Complete the consultation before creating a payment link.");
        }
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank())
            return null;
        return value.trim();
    }

    private record LinkContext(
            ConsultationBooking booking,
            ConsultationPlan plan,
            ConsultationPlanPayment paymentReservation,
            String bookingPlanKey,
            ConsultationPlanPayment existingPayment,
            boolean retry) {
        static LinkContext existing(ConsultationBooking booking, ConsultationPlan plan,
                ConsultationPlanPayment payment) {
            return new LinkContext(booking, plan, payment, booking.getId() + ":" + plan.getId(), payment, false);
        }

        static LinkContext newLink(ConsultationBooking booking, ConsultationPlan plan,
                ConsultationPlanPayment reservation, String key) {
            return new LinkContext(booking, plan, reservation, key, null, false);
        }

        static LinkContext retry(ConsultationPlanPayment reservation, ConsultationBooking booking,
                ConsultationPlan plan, String key) {
            return new LinkContext(booking, plan, reservation, key, reservation, true);
        }
    }
}
