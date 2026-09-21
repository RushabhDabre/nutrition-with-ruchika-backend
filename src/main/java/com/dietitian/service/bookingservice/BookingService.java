package com.dietitian.service.bookingservice;

import com.dietitian.dto.BookingIntakeRequest;
import com.dietitian.dto.CreateOrderResponse;
import com.dietitian.dto.DateAvailability;
import com.dietitian.dto.SlotAvailability;
import com.dietitian.dto.PaymentRecoveryResponse;

import com.dietitian.service.notificationservice.NotificationService;
import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.bookingmodels.BookingStatus;

import com.razorpay.Order;
import com.razorpay.RazorpayException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BookingService {

    // The bookable day: 9AM to 6PM in 1-hour slots (9 slots total).
    // This is the single source of truth for slot times - the frontend
    // doesn't hardcode this list, it just renders whatever
    // GET /api/bookings/availability returns, so changing this list here
    // is enough to change the bookable hours platform-wide.
    private static final List<LocalTime> SLOT_TIMES = List.of(
            LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(11, 0),
            LocalTime.of(12, 0), LocalTime.of(13, 0), LocalTime.of(14, 0),
            LocalTime.of(15, 0), LocalTime.of(16, 0), LocalTime.of(17, 0)
    );

    // How long a PENDING (unpaid) booking holds its slot before it's
    // treated as abandoned and the slot opens back up. Covers someone who
    // starts checkout, closes the Razorpay popup, and never comes back.
    private static final int PENDING_HOLD_MINUTES = 15;

    private static final DateTimeFormatter LABEL_FMT = DateTimeFormatter.ofPattern("h:mm a");

    private final ConsultationBookingRepository repository;
    private final RazorpayService razorpayService;
    private final BookingEmailService emailService;
    private final NotificationService notificationService;

    @Value("${app.meeting-link}")
    private String meetingLink;

    public BookingService(ConsultationBookingRepository repository,
                          RazorpayService razorpayService,
                          BookingEmailService emailService,
                          NotificationService notificationService) {
        this.repository = repository;
        this.razorpayService = razorpayService;
        this.emailService = emailService;
        this.notificationService = notificationService;
    }

    /**
     * Returns all 9 hourly slots for a given date, each flagged available
     * or not. Used by the frontend to render the slot picker.
     */
    public List<SlotAvailability> getAvailableSlots(LocalDate date) {
        LocalDateTime pendingCutoff = LocalDateTime.now().minusMinutes(PENDING_HOLD_MINUTES);
        List<ConsultationBooking> active = repository.findActiveBookingsForDate(date, pendingCutoff);
        Set<LocalTime> takenTimes = active.stream()
                .map(ConsultationBooking::getSlotStartTime)
                .collect(Collectors.toSet());

        return SLOT_TIMES.stream()
                .map(t -> new SlotAvailability(t, t.format(LABEL_FMT), !takenTimes.contains(t)))
                .collect(Collectors.toList());
    }

    /**
     * Same as getAvailableSlots but for a range of upcoming days - powers
     * a tabbed date-picker UI showing several days at once instead of one
     * date at a time.
     */
    public List<DateAvailability> getAvailabilityRange(int days) {
        LocalDate start = LocalDate.now();
        List<DateAvailability> result = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = start.plusDays(i);
            result.add(new DateAvailability(date, getAvailableSlots(date)));
        }
        return result;
    }

    /**
     * Step 1: client submits the intake form. We validate the requested
     * slot is still free, create a Razorpay order, and save a PENDING
     * booking row keyed by that order id. Nothing is confirmed yet - that
     * only happens once payment is verified.
     *
     * NOTE on concurrency: this is a check-then-act pattern (check slot is
     * free, then insert) without a DB-level unique constraint backing it,
     * so it's not perfectly race-proof under high concurrent load - two
     * requests for the exact same slot within milliseconds of each other
     * could theoretically both pass the check. For a single dietitian's
     * booking volume this is a non-issue in practice; if this ever needs
     * to be bulletproof (e.g. many staff/dietitians on the platform), add
     * a DB unique constraint on (booking_date, slot_start_time) scoped to
     * active statuses.
     */
    @Transactional
    public CreateOrderResponse createOrder(BookingIntakeRequest request) {
        if (!SLOT_TIMES.contains(request.getSlotStartTime())) {
            throw new IllegalArgumentException("Invalid time slot selected.");
        }
        if (request.getBookingDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Booking date cannot be in the past.");
        }

        LocalDateTime pendingCutoff = LocalDateTime.now().minusMinutes(PENDING_HOLD_MINUTES);
        List<ConsultationBooking> existing = repository.findActiveBookingsForSlot(
                request.getBookingDate(), request.getSlotStartTime(), pendingCutoff);
        if (!existing.isEmpty()) {
            throw new IllegalStateException("This slot has just been booked by someone else. Please choose another.");
        }

        ConsultationBooking booking = new ConsultationBooking();
        booking.setName(request.getName());
        booking.setAge(request.getAge());
        booking.setGender(request.getGender());
        booking.setWeightKg(request.getWeightKg());
        booking.setHeightCm(request.getHeightCm());
        booking.setGoal(request.getGoal());
        booking.setPhone(request.getPhone());
        booking.setEmail(request.getEmail());
        booking.setCity(request.getCity());
        booking.setDietType(request.getDietType());
        booking.setMedication(request.getMedication());
        booking.setBookingDate(request.getBookingDate());
        booking.setSlotStartTime(request.getSlotStartTime());
        booking.setAmountPaidInr(razorpayService.getConsultationFeeInr());
        booking.setStatus(BookingStatus.PENDING);

        try {
            Order order = razorpayService.createOrder("consult_" + System.currentTimeMillis());
            booking.setRazorpayOrderId(order.get("id"));
            repository.save(booking);

            return new CreateOrderResponse(
                    order.get("id"),
                    Long.parseLong(order.get("amount").toString()),
                    order.get("currency"),
                    razorpayService.getKeyId()
            );
        } catch (RazorpayException e) {
            throw new RuntimeException("Could not create payment order. Please try again.", e);
        }
    }

    /**
     * Step 2: called after the Razorpay checkout popup completes. We
     * independently verify the signature server-side - this is what
     * actually proves the payment is real. Only then do we mark the
     * booking confirmed and fire off both emails.
     */
    @Transactional
    public ConsultationBooking verifyPayment(String orderId, String paymentId, String signature) {
        boolean valid = razorpayService.verifySignature(orderId, paymentId, signature);
        if (!valid) {
            throw new SecurityException("Payment verification failed. Signature mismatch.");
        }

        ConsultationBooking booking = repository.findByRazorpayOrderIdForUpdate(orderId)
                .orElseThrow(() -> new NoSuchElementException("Booking not found for this order"));

        confirmPaidBooking(booking, paymentId);
        dispatchPendingConfirmationEmails(booking);
        return booking;
    }

    /**
     * Called by Razorpay webhooks after the payment has been confirmed by
     * Razorpay. This intentionally does not depend on the browser callback.
     * Email delivery is handled by the retry scheduler so the webhook can
     * acknowledge quickly even when SMTP is slow or unavailable.
     */
    @Transactional
    public ConsultationBooking confirmPaidBookingByWebhook(String orderId, String paymentId, long amountPaise) {
        ConsultationBooking booking = repository.findByRazorpayOrderIdForUpdate(orderId)
                .orElseThrow(() -> new NoSuchElementException("Booking not found for this order"));

        long expectedPaise = booking.getAmountPaidInr() == null
                ? 0L
                : booking.getAmountPaidInr().longValue() * 100L;

        if (expectedPaise > 0L && amountPaise > 0L && expectedPaise != amountPaise) {
            throw new SecurityException("Webhook amount does not match the consultation amount.");
        }

        confirmPaidBooking(booking, paymentId);
        return booking;
    }

    /**
     * Shared idempotent confirmation logic for browser verification and
     * webhook recovery. If the webhook wins the race, the browser callback
     * simply sees the already-confirmed booking.
     */
    @Transactional
    public void confirmPaidBooking(ConsultationBooking booking, String paymentId) {
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            if (booking.getRazorpayPaymentId() == null ||
                    booking.getRazorpayPaymentId().equals(paymentId)) {
                return;
            }
            throw new SecurityException("Booking is already confirmed with a different payment ID.");
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setRazorpayPaymentId(paymentId);
        booking.setMeetingLink(meetingLink);
        booking.setConfirmedAt(LocalDateTime.now());

        repository.save(booking);

        notificationService.createBookingConfirmedNotification(booking);

        emailService.sendClientConfirmation(booking);
        emailService.sendAdminNotification(booking);
    }

    /**
     * Sends any confirmation emails that have not yet been delivered. The
     * boolean flags are persisted so a failed SMTP attempt can be retried.
     */
    @Transactional
    public void dispatchPendingConfirmationEmails(ConsultationBooking booking) {
        boolean changed = false;

        if (!Boolean.TRUE.equals(booking.getClientEmailSent())) {
            if (emailService.sendClientConfirmation(booking)) {
                booking.setClientEmailSent(true);
                booking.setClientEmailSentAt(LocalDateTime.now());
                changed = true;
            }
        }

        if (!Boolean.TRUE.equals(booking.getAdminEmailSent())) {
            if (emailService.sendAdminNotification(booking)) {
                booking.setAdminEmailSent(true);
                booking.setAdminEmailSentAt(LocalDateTime.now());
                changed = true;
            }
        }

        if (changed) {
            repository.save(booking);
        }
    }

    public List<ConsultationBooking> getConfirmedBookings() {
        return repository.findByStatusOrderByConfirmedAtDesc(BookingStatus.CONFIRMED);
    }

    @Transactional
    public void markAsViewed(UUID id) {
        ConsultationBooking booking = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));

        booking.setViewed(true);
        repository.save(booking);
    }

    public long getUnviewedConfirmedBookingCount() {
        return repository.countByStatusAndViewedFalse(BookingStatus.CONFIRMED);
    }

    @Transactional
    public PaymentRecoveryResponse getPaymentRecoveryStatus(String orderId) {

        ConsultationBooking booking = repository
                .findByRazorpayOrderId(orderId)
                .orElse(null);

        if (booking == null) {
            return new PaymentRecoveryResponse(
                    "NOT_FOUND",
                    null,
                    null,
                    null
            );
        }

        // Already confirmed in our database.
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return new PaymentRecoveryResponse(
                    "CONFIRMED",
                    booking.getBookingDate().toString(),
                    booking.getSlotStartTime().toString(),
                    booking.getAmountPaidInr()
            );
        }

        String razorpayStatus = razorpayService.getOrderStatus(orderId);

        // Razorpay confirms payment was captured
        if ("paid".equalsIgnoreCase(razorpayStatus)) {

            String paymentId =
                    razorpayService.getCapturedPaymentId(orderId);

            if (paymentId != null) {

                booking.setStatus(BookingStatus.CONFIRMED);
                booking.setRazorpayPaymentId(paymentId);
                booking.setConfirmedAt(LocalDateTime.now());
                booking.setMeetingLink(meetingLink);

                repository.save(booking);

                // Send confirmation emails
                try {
                    emailService.sendClientConfirmation(booking);
                    emailService.sendAdminNotification(booking);
                } catch (Exception e) {
                    // Email failure should not undo payment confirmation
                    System.out.println("Payment confirmed but email notification failed for booking {}" + booking.getId() + " " + e);
                }

                return new PaymentRecoveryResponse(
                        "CONFIRMED",
                        booking.getBookingDate().toString(),
                        booking.getSlotStartTime().toString(),
                        booking.getAmountPaidInr()
                );
            }

            // Razorpay says paid but payment record isn't available yet
            return new PaymentRecoveryResponse(
                    "PAID",
                    booking.getBookingDate().toString(),
                    booking.getSlotStartTime().toString(),
                    booking.getAmountPaidInr()
            );
        }

        return new PaymentRecoveryResponse(
                "PENDING",
                booking.getBookingDate().toString(),
                booking.getSlotStartTime().toString(),
                booking.getAmountPaidInr()
        );
    }
}
