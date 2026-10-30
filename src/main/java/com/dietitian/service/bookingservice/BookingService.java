package com.dietitian.service.bookingservice;

import com.dietitian.dto.BookingIntakeRequest;
import com.dietitian.dto.ClinicalIntakeUpdateRequest;
import com.dietitian.dto.CreateOrderResponse;
import com.dietitian.dto.DateAvailability;
import com.dietitian.dto.SlotAvailability;
import com.dietitian.dto.PaymentRecoveryResponse;
import com.dietitian.dto.CreateManualClientRequest;

import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.bookingmodels.BookingStatus;
import com.dietitian.models.bookingmodels.MeetingStatus;

import com.razorpay.Order;
import com.razorpay.RazorpayException;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    // The bookable day: 9AM to 6PM in 1-hour slots (9 slots total).
    // This is the single source of truth for slot times - the frontend
    // doesn't hardcode this list, it just renders whatever
    // GET /api/bookings/availability returns, so changing this list here
    // is enough to change the bookable hours platform-wide.
    private static final List<LocalTime> SLOT_TIMES = List.of(
            LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(11, 0),
            LocalTime.of(12, 0), LocalTime.of(13, 0), LocalTime.of(14, 0),
            LocalTime.of(15, 0), LocalTime.of(16, 0), LocalTime.of(17, 0));

    // How long a PENDING (unpaid) booking holds its slot before it's
    // treated as abandoned and the slot opens back up. Covers someone who
    // starts checkout, closes the Razorpay popup, and never comes back.
    private static final int PENDING_HOLD_MINUTES = 15;

    private static final DateTimeFormatter LABEL_FMT = DateTimeFormatter.ofPattern("h:mm a");

    private final ConsultationBookingRepository repository;
    private final RazorpayService razorpayService;
    private final BookingEmailService emailService;
    private final com.dietitian.service.notificationservice.WhatsAppService whatsAppService;
    private final com.dietitian.service.availabilityservice.AvailabilityService availabilityService;
    private final com.dietitian.repository.employeerepository.EmployeeClientAccessRepository clientAccessRepository;
    private final com.dietitian.repository.documentrepository.ClientDocumentRepository documentRepository;
    private final com.dietitian.repository.consultationrepository.ConsultationPlanPaymentRepository planPaymentRepository;
    private final com.dietitian.repository.notificationrepository.NotificationRepository notificationRepository;
    private final TransactionTemplate transactionTemplate;

    @Value("${app.meeting-link}")
    private String meetingLink;

    @Value("${app.time-zone:Asia/Kolkata}")
    private String appTimeZone;

    public BookingService(ConsultationBookingRepository repository,
            RazorpayService razorpayService,
            BookingEmailService emailService,
            com.dietitian.service.availabilityservice.AvailabilityService availabilityService,
            com.dietitian.service.notificationservice.WhatsAppService whatsAppService,
            com.dietitian.repository.employeerepository.EmployeeClientAccessRepository clientAccessRepository,
            com.dietitian.repository.documentrepository.ClientDocumentRepository documentRepository,
            com.dietitian.repository.consultationrepository.ConsultationPlanPaymentRepository planPaymentRepository,
            com.dietitian.repository.notificationrepository.NotificationRepository notificationRepository,
            PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.razorpayService = razorpayService;
        this.emailService = emailService;
        this.availabilityService = availabilityService;
        this.whatsAppService = whatsAppService;
        this.clientAccessRepository = clientAccessRepository;
        this.documentRepository = documentRepository;
        this.planPaymentRepository = planPaymentRepository;
        this.notificationRepository = notificationRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * Returns all 9 hourly slots for a given date, each flagged available
     * or not. Used by the frontend to render the slot picker.
     */
    public List<SlotAvailability> getAvailableSlots(LocalDate date) {
        ZonedDateTime now = zonedNow();
        LocalDateTime pendingCutoff = now.toLocalDateTime().minusMinutes(PENDING_HOLD_MINUTES);
        List<ConsultationBooking> active = repository.findActiveBookingsForDate(date, pendingCutoff);
        Set<LocalTime> takenTimes = active.stream()
                .map(ConsultationBooking::getSlotStartTime)
                .collect(Collectors.toSet());

        return buildAvailability(date, takenTimes, now);
    }

    /**
     * Returns availability for a range using one database query instead of
     * one query per date. This keeps the public date picker cheap as the
     * visible booking window grows.
     */
    public List<DateAvailability> getAvailabilityRange(int days) {
        LocalDate start = currentDate();
        LocalDate end = start.plusDays(days - 1L);
        ZonedDateTime now = zonedNow();
        LocalDateTime pendingCutoff = now.toLocalDateTime().minusMinutes(PENDING_HOLD_MINUTES);

        List<ConsultationBooking> active = repository.findActiveBookingsForDateRange(
                start, end, pendingCutoff);

        Map<LocalDate, Set<LocalTime>> takenByDate = active.stream()
                .collect(Collectors.groupingBy(
                        ConsultationBooking::getBookingDate,
                        Collectors.mapping(
                                ConsultationBooking::getSlotStartTime,
                                Collectors.toSet())));

        List<DateAvailability> result = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate date = start.plusDays(i);
            result.add(new DateAvailability(
                    date,
                    buildAvailability(date, takenByDate.getOrDefault(date, Collections.emptySet()), now)));
        }
        return result;
    }

    /**
     * Step 1: reserve the requested slot in a short DB transaction, then
     * create the Razorpay order outside that transaction. A PostgreSQL
     * transaction-scoped advisory lock serializes requests for the same
     * exact date/time slot, eliminating the check-then-insert race without
     * holding a DB connection while waiting on Razorpay.
     */
    public CreateOrderResponse createOrder(BookingIntakeRequest request) {
        if (!SLOT_TIMES.contains(request.getSlotStartTime())) {
            throw new IllegalArgumentException("Invalid time slot selected.");
        }

        ZonedDateTime now = zonedNow();
        LocalDate bookingDate = request.getBookingDate();
        LocalTime slotStartTime = request.getSlotStartTime();

        if (bookingDate.isBefore(now.toLocalDate())) {
            throw new IllegalArgumentException("Booking date cannot be in the past.");
        }

        if (bookingDate.equals(now.toLocalDate()) && !slotStartTime.isAfter(now.toLocalTime())) {
            throw new IllegalArgumentException("This time slot has already started. Please choose another slot.");
        }

        Set<LocalTime> blockedSlots = availabilityService.getBlockedSlotsForDate(bookingDate);
        if (blockedSlots.contains(slotStartTime)) {
            throw new IllegalArgumentException(
                    "This slot is not available. The dietitian has marked it as unavailable.");
        }

        final ConsultationBooking booking = new ConsultationBooking();
        booking.setName(request.getName());
        booking.setAge(request.getAge() != null ? request.getAge() : 0);
        booking.setGender(request.getGender() != null && !request.getGender().isBlank() ? request.getGender() : "Pending Intake");
        booking.setWeightKg(request.getWeightKg() != null ? request.getWeightKg() : 0.0);
        booking.setHeightCm(request.getHeightCm() != null ? request.getHeightCm() : 0.0);
        booking.setGoal(request.getGoal());
        booking.setPhone(request.getPhone());
        booking.setEmail(request.getEmail());
        booking.setCity(request.getCity() != null && !request.getCity().isBlank() ? request.getCity() : "Pending Intake");
        booking.setDietType(request.getDietType() != null && !request.getDietType().isBlank() ? request.getDietType() : "Pending Intake");
        booking.setMedication(request.getMedication());
        booking.setBookingDate(bookingDate);
        booking.setSlotStartTime(slotStartTime);
        booking.setAmountPaidInr(razorpayService.getConsultationFeeInr());
        booking.setStatus(BookingStatus.PENDING);
        booking.setMeetingStatus(MeetingStatus.NOT_STARTED);

        String slotLockKey = bookingDate + ":" + slotStartTime;

        transactionTemplate.execute(status -> {
            repository.acquireSlotLock(slotLockKey);

            LocalDateTime pendingCutoff = zonedNow()
                    .toLocalDateTime()
                    .minusMinutes(PENDING_HOLD_MINUTES);

            List<ConsultationBooking> existing = repository.findActiveBookingsForSlot(
                    bookingDate, slotStartTime, pendingCutoff);

            if (!existing.isEmpty()) {
                throw new IllegalStateException(
                        "This slot has just been booked by someone else. Please choose another.");
            }

            repository.save(booking);
            return null;
        });

        try {
            Order order = razorpayService.createOrder("consult_" + booking.getId());
            String orderId = order.get("id");

            transactionTemplate.executeWithoutResult(status -> {
                ConsultationBooking persisted = repository.findById(booking.getId())
                        .orElseThrow(() -> new NoSuchElementException("Booking reservation could not be found"));
                persisted.setRazorpayOrderId(orderId);
                repository.save(persisted);
            });

            return new CreateOrderResponse(
                    orderId,
                    Long.parseLong(order.get("amount").toString()),
                    order.get("currency"),
                    razorpayService.getKeyId());
        } catch (RazorpayException e) {
            transactionTemplate.executeWithoutResult(
                    status -> repository.findById(booking.getId()).ifPresent(existing -> {
                        if (existing.getStatus() == BookingStatus.PENDING) {
                            existing.setStatus(BookingStatus.CANCELLED);
                            repository.save(existing);
                        }
                    }));

            log.error(
                    "Failed to create Razorpay order bookingId={} date={} slot={}",
                    booking.getId(),
                    booking.getBookingDate(),
                    booking.getSlotStartTime(),
                    e);
            throw new RuntimeException("Could not create payment order. Please try again.", e);
        }
    }

    /**
     * Step 2: called after the Razorpay checkout popup completes. We
     * independently verify the signature server-side - this is what
     * actually proves the payment is real. Only then do we mark the
     * booking confirmed; confirmation emails are handled separately by
     * the retry scheduler so SMTP cannot hold the payment transaction.
     */
    public ConsultationBooking verifyPayment(String orderId, String paymentId, String signature) {
        log.info("Payment verification requested. orderId={}, paymentId={}", orderId, paymentId);

        boolean valid = razorpayService.verifySignature(orderId, paymentId, signature);

        if (!valid) {
            log.warn("Payment signature verification failed orderId={} paymentId={}", orderId, paymentId);
            throw new SecurityException("Payment verification failed. Signature mismatch.");
        }

        return confirmPaymentAtomically(orderId, paymentId, null);
    };

    /**
     * Called by Razorpay webhooks after the payment has been confirmed by
     * Razorpay. This intentionally does not depend on the browser callback.
     * Email delivery is handled by the retry scheduler so the webhook can
     * acknowledge quickly even when SMTP is slow or unavailable.
     */
    public ConsultationBooking confirmPaidBookingByWebhook(String orderId, String paymentId, long amountPaise) {
        ConsultationBooking booking = repository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new NoSuchElementException("Booking not found for this order"));

        long expectedPaise = booking.getAmountPaidInr() == null
                ? 0L
                : booking.getAmountPaidInr().longValue() * 100L;

        if (expectedPaise > 0L && amountPaise > 0L && expectedPaise != amountPaise) {
            throw new SecurityException("Webhook amount does not match the consultation amount.");
        }

        return confirmPaymentAtomically(orderId, paymentId, amountPaise);
    }

    /**
     * Shared idempotent confirmation logic for browser verification and
     * webhook recovery. If the webhook wins the race, the browser callback
     * simply sees the already-confirmed booking.
     */
    // public void confirmPaidBooking(ConsultationBooking booking, String paymentId)
    // {
    // if (booking.getStatus() == BookingStatus.CONFIRMED) {
    // if (booking.getRazorpayPaymentId() == null ||
    // booking.getRazorpayPaymentId().equals(paymentId)) {
    // return;
    // }
    // throw new SecurityException("Booking is already confirmed with a different
    // payment ID.");
    // }

    // booking.setStatus(BookingStatus.CONFIRMED);
    // booking.setRazorpayPaymentId(paymentId);
    // booking.setMeetingLink(meetingLink);
    // booking.setMeetingStatus(MeetingStatus.NOT_STARTED);
    // booking.setConfirmedAt(zonedNow().toLocalDateTime());

    // repository.save(booking);

    // log.info(
    // "Booking confirmed bookingId={} orderId={} paymentId={}",
    // booking.getId(),
    // booking.getRazorpayOrderId(),
    // paymentId);

    // notificationService.createBookingConfirmedNotification(booking);
    // }

    /**
     * Sends any confirmation emails that have not yet been delivered. The
     * boolean flags are persisted so a failed SMTP attempt can be retried.
     */
    public void dispatchPendingConfirmationEmails(ConsultationBooking booking) {
        if (booking == null || booking.getId() == null) {
            return;
        }

        if (!Boolean.TRUE.equals(booking.getClientEmailSent())) {
            boolean sent = emailService.sendClientConfirmation(booking);

            if (sent) {
                transactionTemplate.executeWithoutResult(
                        status -> repository.markClientEmailSentIfPending(
                                booking.getId(),
                                zonedNow().toLocalDateTime()));
            }
        }

        if (!Boolean.TRUE.equals(booking.getAdminEmailSent())) {
            boolean sent = emailService.sendAdminNotification(booking);

            if (sent) {
                transactionTemplate.executeWithoutResult(
                        status -> repository.markAdminEmailSentIfPending(
                                booking.getId(),
                                zonedNow().toLocalDateTime()));
            }
        }

        if (!Boolean.TRUE.equals(booking.getWhatsappConfirmationSent())) {
            boolean sent = whatsAppService.sendBookingConfirmation(booking);
            if (sent) {
                booking.setWhatsappConfirmationSent(true);
                repository.save(booking);
            }
            // Notify Dietitian (Admin) via WhatsApp that appointment confirmation was sent
            whatsAppService.sendAdminBookingNotification(booking);
        }
    }

    public List<ConsultationBooking> getConfirmedBookings() {
        List<ConsultationBooking> bookings = repository.findByStatusOrderByConfirmedAtDesc(BookingStatus.CONFIRMED);
        syncMeetingStatuses(bookings);
        return bookings;
    }

    @Transactional
    public ConsultationBooking updateMeetingStatus(UUID id, MeetingStatus requestedStatus) {
        if (requestedStatus != MeetingStatus.MEETING_COMPLETED) {
            throw new IllegalArgumentException("Only Meeting Completed can be selected manually.");
        }

        ConsultationBooking booking = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Only confirmed bookings can have a meeting status.");
        }

        ZonedDateTime now = zonedNow();
        ZonedDateTime appointmentStart = ZonedDateTime.of(
                booking.getBookingDate(),
                booking.getSlotStartTime(),
                now.getZone());

        if (now.isBefore(appointmentStart)) {
            throw new IllegalStateException("Meeting cannot be completed before the scheduled start time.");
        }

        if (booking.getMeetingStatus() != MeetingStatus.MEETING_COMPLETED) {
            booking.setMeetingStatus(MeetingStatus.MEETING_COMPLETED);
            booking.setMeetingCompletedAt(now.toLocalDateTime());
            repository.save(booking);
        }

        return booking;
    }

    @Transactional
    public void markAsViewed(UUID id) {
        ConsultationBooking booking = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));

        booking.setViewed(true);
        repository.save(booking);
    }

    @Transactional
    public ConsultationBooking updateClientWorkspace(UUID id, String driveFolderUrl, String clinicalNotes) {
        ConsultationBooking booking = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));

        booking.setDriveFolderUrl(driveFolderUrl != null && !driveFolderUrl.isBlank() ? driveFolderUrl.trim() : null);
        booking.setClinicalNotes(clinicalNotes != null && !clinicalNotes.isBlank() ? clinicalNotes.trim() : null);
        return repository.save(booking);
    }

    @Transactional
    public ConsultationBooking toggleBookingDisabled(UUID id) {
        ConsultationBooking booking = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found: " + id));
        boolean current = Boolean.TRUE.equals(booking.getDisabled());
        boolean nextState = !current;
        booking.setDisabled(nextState);
        if (nextState) {
            clientAccessRepository.deleteByBookingId(id);
        }
        ConsultationBooking saved = repository.save(booking);
        log.info("Toggled disabled status for booking id={} name={} now={}", id, booking.getName(), nextState);
        return saved;
    }

    @Transactional
    public void deleteBooking(UUID id) {
        ConsultationBooking booking = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found: " + id));

        clientAccessRepository.deleteByBookingId(id);
        documentRepository.deleteByBookingId(id);
        planPaymentRepository.deleteByBookingId(id);
        notificationRepository.deleteByBookingId(id);
        repository.delete(booking);

        log.info("Permanently deleted booking id={} name={}", id, booking.getName());
    }

    @Transactional
    public ConsultationBooking createManualClient(CreateManualClientRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Client name is required");
        }
        if (request.getPhone() == null || request.getPhone().isBlank()) {
            throw new IllegalArgumentException("Client phone number is required");
        }

        String cleanPhone = request.getPhone().trim();
        String name = request.getName().trim();

        ConsultationBooking booking = new ConsultationBooking();
        booking.setName(name);
        booking.setPhone(cleanPhone);

        String email = request.getEmail() != null && !request.getEmail().isBlank()
                ? request.getEmail().trim()
                : (cleanPhone.replaceAll("\\D", "") + "@directclient.local");
        booking.setEmail(email);

        booking.setAge(request.getAge() != null && request.getAge() > 0 ? request.getAge() : 30);
        booking.setGender(request.getGender() != null && !request.getGender().isBlank() ? request.getGender().trim() : "FEMALE");
        booking.setWeightKg(request.getWeightKg() != null && request.getWeightKg() > 0 ? request.getWeightKg() : 60.0);
        booking.setHeightCm(request.getHeightCm() != null && request.getHeightCm() > 0 ? request.getHeightCm() : 165.0);
        booking.setCity(request.getCity() != null && !request.getCity().isBlank() ? request.getCity().trim() : "Direct / Walk-in");
        booking.setGoal(request.getGoal() != null && !request.getGoal().isBlank() ? request.getGoal().trim() : "General Nutrition & Health");
        booking.setDietType(request.getDietType() != null && !request.getDietType().isBlank() ? request.getDietType().trim() : "Vegetarian");
        booking.setMedication(request.getMedication() != null && !request.getMedication().isBlank() ? request.getMedication().trim() : null);

        LocalDate bookingDate = request.getBookingDate() != null ? request.getBookingDate() : LocalDate.now();
        LocalTime slotTime = request.getSlotStartTime() != null ? request.getSlotStartTime() : LocalTime.of(10, 0);
        booking.setBookingDate(bookingDate);
        booking.setSlotStartTime(slotTime);

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setAmountPaidInr(0);
        booking.setConsultationFeeAdjustable(false);

        boolean isCompleted = request.getMarkMeetingCompleted() == null || Boolean.TRUE.equals(request.getMarkMeetingCompleted());
        if (isCompleted) {
            booking.setMeetingStatus(MeetingStatus.MEETING_COMPLETED);
            booking.setMeetingCompletedAt(LocalDateTime.now());
        } else {
            booking.setMeetingStatus(MeetingStatus.NOT_STARTED);
        }

        booking.setDriveFolderUrl(request.getDriveFolderUrl() != null && !request.getDriveFolderUrl().isBlank() ? request.getDriveFolderUrl().trim() : null);
        booking.setClinicalNotes(request.getClinicalNotes() != null && !request.getClinicalNotes().isBlank() ? request.getClinicalNotes().trim() : null);

        booking.setViewed(true);
        booking.setClientEmailSent(true);
        booking.setAdminEmailSent(true);
        booking.setWhatsappConfirmationSent(true);
        booking.setWhatsappReminderSent(true);

        booking.setRazorpayOrderId("MANUAL_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        booking.setRazorpayPaymentId("DIRECT_CLIENT");
        booking.setConfirmedAt(LocalDateTime.now());
        booking.setCreatedAt(LocalDateTime.now());

        ConsultationBooking saved = repository.save(booking);
        log.info("Created manual client booking {} for {}", saved.getId(), saved.getName());
        return saved;
    }

    public long getUnviewedConfirmedBookingCount() {
        return repository.countByStatusAndViewedFalse(BookingStatus.CONFIRMED);
    }

    public PaymentRecoveryResponse getPaymentRecoveryStatus(String orderId) {
        ConsultationBooking booking = repository.findByRazorpayOrderId(orderId).orElse(null);

        if (booking == null) {
            return new PaymentRecoveryResponse("NOT_FOUND", null, null, null);
        }

        // Already confirmed in our database.
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return toRecoveryResponse(booking, "CONFIRMED");
        }

        // These are external Razorpay calls and must stay outside any DB
        // transaction so a slow provider response cannot consume a Hikari
        // connection while we wait.
        String razorpayStatus = razorpayService.getOrderStatus(orderId);

        // Razorpay order no longer exists.
        if (razorpayStatus == null) {
            return new PaymentRecoveryResponse("NOT_FOUND", null, null, null);
        }

        if ("paid".equalsIgnoreCase(razorpayStatus)) {
            String paymentId = razorpayService.getCapturedPaymentId(orderId);

            if (paymentId != null) {
                ConsultationBooking confirmed = confirmPaymentAtomically(orderId, paymentId, null);
                return toRecoveryResponse(confirmed, "CONFIRMED");
            }

            // Razorpay says paid but the captured payment record is not
            // available yet. The caller may retry later without paying again.
            return toRecoveryResponse(booking, "PAID");
        }

        return toRecoveryResponse(booking, "PENDING");
    }

    private List<SlotAvailability> buildAvailability(
            LocalDate date,
            Set<LocalTime> takenTimes,
            ZonedDateTime now) {

        Set<LocalTime> blockedSlots = availabilityService.getBlockedSlotsForDate(date);

        return SLOT_TIMES.stream()
                .map(t -> {
                    boolean past = date.isBefore(now.toLocalDate())
                            || (date.equals(now.toLocalDate()) && !t.isAfter(now.toLocalTime()));
                    boolean available = !past && !takenTimes.contains(t) && !blockedSlots.contains(t);
                    return new SlotAvailability(t, t.format(LABEL_FMT), available);
                })
                .collect(Collectors.toList());
    }

    private void syncMeetingStatuses(List<ConsultationBooking> bookings) {
        ZonedDateTime now = zonedNow();
        for (ConsultationBooking booking : bookings) {
            if (booking.getMeetingStatus() == MeetingStatus.MEETING_COMPLETED) {
                continue;
            }

            ZonedDateTime appointmentStart = ZonedDateTime.of(
                    booking.getBookingDate(),
                    booking.getSlotStartTime(),
                    now.getZone());

            MeetingStatus effective = now.isBefore(appointmentStart)
                    ? MeetingStatus.NOT_STARTED
                    : MeetingStatus.MEETING_PENDING;

            if (booking.getMeetingStatus() != effective) {
                // This is an effective/display status only. We intentionally
                // do not persist MEETING_PENDING on every dashboard refresh.
                // The only user action that changes the stored lifecycle state
                // is selecting Meeting Completed.
                booking.setMeetingStatus(effective);
            }
        }
    }

    private ZonedDateTime zonedNow() {
        return ZonedDateTime.now(ZoneId.of(appTimeZone));
    }

    private LocalDate currentDate() {
        return zonedNow().toLocalDate();
    }

    private PaymentRecoveryResponse toRecoveryResponse(ConsultationBooking booking, String status) {
        return new PaymentRecoveryResponse(
                status,
                booking.getBookingDate().toString(),
                booking.getSlotStartTime().toString(),
                booking.getAmountPaidInr());
    }

    private ConsultationBooking confirmPaymentAtomically(String orderId, String paymentId, Long amountPaise) {
        return transactionTemplate.execute(status -> {
            ConsultationBooking booking = repository.findByRazorpayOrderId(orderId)
                    .orElseThrow(() -> new java.util.NoSuchElementException("Booking not found for this order"));

            if (amountPaise != null) {
                long expectedPaise = booking.getAmountPaidInr() == null
                        ? 0L
                        : booking.getAmountPaidInr().longValue() * 100L;
                if (expectedPaise > 0L && amountPaise > 0L && expectedPaise != amountPaise) {
                    throw new SecurityException("Webhook amount does not match the consultation amount.");
                }
            }

            if (booking.getStatus() == BookingStatus.CONFIRMED) {
                validateAlreadyConfirmedPayment(booking, paymentId);
                return booking;
            }

            if (booking.getStatus() != BookingStatus.PENDING) {
                throw new IllegalStateException("This booking is no longer available for payment confirmation.");
            }

            LocalDateTime confirmedAt = zonedNow().toLocalDateTime();
            int updated = repository.confirmPaymentIfPending(
                    orderId, paymentId, meetingLink, MeetingStatus.NOT_STARTED,
                    confirmedAt, BookingStatus.PENDING, BookingStatus.CONFIRMED);

            if (updated == 0) {
                ConsultationBooking current = repository.findByRazorpayOrderId(orderId)
                        .orElseThrow(() -> new java.util.NoSuchElementException("Booking not found for this order"));
                validateAlreadyConfirmedPayment(current, paymentId);
                return current;
            }

            return repository.findByRazorpayOrderId(orderId)
                    .orElseThrow(() -> new java.util.NoSuchElementException("Booking not found after confirmation"));
        });
    }

    private void validateAlreadyConfirmedPayment(ConsultationBooking booking, String paymentId) {
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Booking is not confirmed.");
        }

        String existingPaymentId = booking.getRazorpayPaymentId();

        if (existingPaymentId == null || existingPaymentId.equals(paymentId)) {
            return;
        }

        log.error(
                "Payment ID mismatch for already confirmed booking. " +
                        "bookingId={} orderId={} existingPaymentId={} receivedPaymentId={}",
                booking.getId(),
                booking.getRazorpayOrderId(),
                existingPaymentId,
                paymentId);

        throw new SecurityException("Booking is already confirmed with a different payment.");
    }

    @Transactional
    public ConsultationBooking updateClinicalIntake(UUID id, ClinicalIntakeUpdateRequest req) {
        ConsultationBooking booking = repository.findById(id)
                .orElseThrow(() -> new java.util.NoSuchElementException("Booking not found: " + id));

        if (req.getAge() != null && req.getAge() > 0) booking.setAge(req.getAge());
        if (req.getGender() != null && !req.getGender().isBlank()) booking.setGender(req.getGender());
        if (req.getWeightKg() != null && req.getWeightKg() > 0) booking.setWeightKg(req.getWeightKg());
        if (req.getHeightCm() != null && req.getHeightCm() > 0) booking.setHeightCm(req.getHeightCm());
        if (req.getCity() != null && !req.getCity().isBlank()) booking.setCity(req.getCity());
        if (req.getDietType() != null && !req.getDietType().isBlank()) booking.setDietType(req.getDietType());
        if (req.getMedication() != null) booking.setMedication(req.getMedication());

        log.info("Updated clinical intake for booking ID: {}", id);
        return repository.save(booking);
    }

}
