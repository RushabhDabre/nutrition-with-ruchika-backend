package com.dietitian.controller.bookingcontroller;

import com.dietitian.dto.*;
import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.employeemodels.Employee;
import com.dietitian.service.bookingservice.BookingService;
import com.dietitian.service.employeeservice.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api")
public class BookingController {

    private final BookingService bookingService;
    private final EmployeeService employeeService;

    public BookingController(BookingService bookingService, EmployeeService employeeService) {
        this.bookingService = bookingService;
        this.employeeService = employeeService;
    }

    @PostMapping("/bookings/create-order")
    public ResponseEntity<CreateOrderResponse> createOrder(@Valid @RequestBody BookingIntakeRequest request) {
        return ResponseEntity.ok(bookingService.createOrder(request));
    }

    @PostMapping("/bookings/verify-payment")
    public ResponseEntity<?> verifyPayment(@Valid @RequestBody VerifyPaymentRequest request) {
        ConsultationBooking booking = bookingService.verifyPayment(
                request.getRazorpayOrderId(),
                request.getRazorpayPaymentId(),
                request.getRazorpaySignature()
        );
        return ResponseEntity.ok(new VerifyPaymentResponse(true, booking));
    }

    @PostMapping("/bookings/{id}/intake")
    public ResponseEntity<?> updateIntake(
            @PathVariable UUID id,
            @RequestBody ClinicalIntakeUpdateRequest request) {
        ConsultationBooking updated = bookingService.updateClinicalIntake(id, request);
        return ResponseEntity.ok(Map.of("success", true, "booking", updated));
    }

    @GetMapping("/bookings/availability")
    public ResponseEntity<List<SlotAvailability>> getAvailability(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(bookingService.getAvailableSlots(date));
    }

    @GetMapping("/bookings/availability-range")
    public ResponseEntity<List<DateAvailability>> getAvailabilityRange(
            @RequestParam(defaultValue = "7") int days) {
        if (days < 1 || days > 30) {
            throw new IllegalArgumentException("days must be between 1 and 30");
        }
        return ResponseEntity.ok(bookingService.getAvailabilityRange(days));
    }

    /**
     * Admin & Employee Bookings List:
     * - Super Admin sees all bookings with full financial data.
     * - Employee sees ONLY assigned clients, and payment fields are completely zeroed/stripped.
     */
    @GetMapping("/admin/bookings")
    public ResponseEntity<List<ConsultationBooking>> getBookings(Authentication authentication) {
        List<ConsultationBooking> allBookings = bookingService.getConfirmedBookings();
        if (isSuperAdmin(authentication)) {
            return ResponseEntity.ok(allBookings);
        }

        Employee employee = getAuthenticatedEmployee(authentication);
        if (employee == null) {
            return ResponseEntity.ok(List.of());
        }

        List<UUID> assignedIds = employeeService.getAssignedBookingIds(employee.getId());
        Set<UUID> assignedSet = new HashSet<>(assignedIds);

        List<ConsultationBooking> filtered = allBookings.stream()
                .filter(b -> assignedSet.contains(b.getId()) && !Boolean.TRUE.equals(b.getDisabled()))
                .map(this::sanitizeForEmployee)
                .toList();

        return ResponseEntity.ok(filtered);
    }

    @GetMapping("/admin/bookings/unviewed-count")
    public ResponseEntity<Long> getUnviewedBookingCount(Authentication authentication) {
        if (isSuperAdmin(authentication)) {
            return ResponseEntity.ok(bookingService.getUnviewedConfirmedBookingCount());
        }

        Employee employee = getAuthenticatedEmployee(authentication);
        if (employee == null) {
            return ResponseEntity.ok(0L);
        }

        List<UUID> assignedIds = employeeService.getAssignedBookingIds(employee.getId());
        Set<UUID> assignedSet = new HashSet<>(assignedIds);

        long count = bookingService.getConfirmedBookings().stream()
                .filter(b -> assignedSet.contains(b.getId()) && !Boolean.TRUE.equals(b.getDisabled()) && Boolean.FALSE.equals(b.getViewed()))
                .count();

        return ResponseEntity.ok(count);
    }

    @PatchMapping("/admin/bookings/{id}/meeting-status")
    public ResponseEntity<?> updateMeetingStatus(
            @PathVariable UUID id,
            @Valid @RequestBody MeetingStatusRequest request,
            Authentication authentication
    ) {
        if (!hasAccessToBooking(authentication, id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        ConsultationBooking updated = bookingService.updateMeetingStatus(id, request.getStatus());
        if (!isSuperAdmin(authentication)) {
            updated = sanitizeForEmployee(updated);
        }
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/admin/bookings/{id}/viewed")
    public ResponseEntity<Void> markBookingAsViewed(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        if (!hasAccessToBooking(authentication, id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        bookingService.markAsViewed(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/admin/bookings/{id}/client-workspace")
    public ResponseEntity<?> updateClientWorkspace(
            @PathVariable UUID id,
            @RequestBody ClientWorkspaceRequest request,
            Authentication authentication
    ) {
        if (!hasAccessToBooking(authentication, id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        ConsultationBooking updated = bookingService.updateClientWorkspace(id, request.getDriveFolderUrl(), request.getClinicalNotes());
        if (!isSuperAdmin(authentication)) {
            updated = sanitizeForEmployee(updated);
        }
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/admin/bookings/manual-client")
    public ResponseEntity<ConsultationBooking> createManualClient(
            @Valid @RequestBody CreateManualClientRequest request,
            Authentication authentication
    ) {
        if (!isSuperAdmin(authentication)) {
            Employee emp = getAuthenticatedEmployee(authentication);
            if (emp == null || !employeeService.hasPermission(emp, "CREATE_CLIENT")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            ConsultationBooking created = bookingService.createManualClient(request);
            employeeService.assignClients(emp.getId(), List.of(created.getId()));
            return ResponseEntity.status(HttpStatus.CREATED).body(sanitizeForEmployee(created));
        }

        ConsultationBooking created = bookingService.createManualClient(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/admin/bookings/{id}/toggle-disabled")
    public ResponseEntity<?> toggleBookingDisabled(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        if (!isSuperAdmin(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        ConsultationBooking updated = bookingService.toggleBookingDisabled(id);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/admin/bookings/{id}")
    public ResponseEntity<Void> deleteBooking(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        if (!isSuperAdmin(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        bookingService.deleteBooking(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/bookings/payment-status")
    public ResponseEntity<PaymentRecoveryResponse> getPaymentRecoveryStatus(
            @RequestParam String orderId
    ) {
        return ResponseEntity.ok(
                bookingService.getPaymentRecoveryStatus(orderId)
        );
    }

    private boolean isSuperAdmin(Authentication authentication) {
        if (authentication == null) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
    }

    private Employee getAuthenticatedEmployee(Authentication authentication) {
        if (authentication == null) return null;
        return employeeService.findByUsername(authentication.getName()).orElse(null);
    }

    private boolean hasAccessToBooking(Authentication authentication, UUID bookingId) {
        if (isSuperAdmin(authentication)) return true;
        Employee emp = getAuthenticatedEmployee(authentication);
        return emp != null && employeeService.hasClientAccess(emp.getId(), bookingId);
    }

    private ConsultationBooking sanitizeForEmployee(ConsultationBooking original) {
        ConsultationBooking copy = new ConsultationBooking();
        copy.setId(original.getId());
        copy.setName(original.getName());
        copy.setAge(original.getAge());
        copy.setGender(original.getGender());
        copy.setWeightKg(original.getWeightKg());
        copy.setHeightCm(original.getHeightCm());
        copy.setGoal(original.getGoal());
        copy.setPhone(original.getPhone());
        copy.setEmail(original.getEmail());
        copy.setCity(original.getCity());
        copy.setDietType(original.getDietType());
        copy.setMedication(original.getMedication());
        copy.setBookingDate(original.getBookingDate());
        copy.setSlotStartTime(original.getSlotStartTime());
        copy.setStatus(original.getStatus());
        // Strip payment fields
        copy.setAmountPaidInr(0);
        copy.setConsultationFeeAdjustable(false);
        copy.setRazorpayOrderId(null);
        copy.setRazorpayPaymentId(null);
        // Meeting & Workspace fields
        copy.setMeetingLink(original.getMeetingLink());
        copy.setMeetingStatus(original.getMeetingStatus());
        copy.setMeetingCompletedAt(original.getMeetingCompletedAt());
        copy.setDriveFolderUrl(original.getDriveFolderUrl());
        copy.setClinicalNotes(original.getClinicalNotes());
        copy.setViewed(original.getViewed());
        copy.setWhatsappReminderSent(original.getWhatsappReminderSent());
        copy.setWhatsappConfirmationSent(original.getWhatsappConfirmationSent());
        copy.setDisabled(original.getDisabled());
        copy.setCreatedAt(original.getCreatedAt());
        copy.setConfirmedAt(original.getConfirmedAt());
        return copy;
    }

    record VerifyPaymentResponse(boolean success, ConsultationBooking booking) {}
}
