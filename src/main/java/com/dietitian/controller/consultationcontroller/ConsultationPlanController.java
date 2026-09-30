package com.dietitian.controller.consultationcontroller;

import com.dietitian.dto.CreateConsultationPlanRequest;
import com.dietitian.dto.PaymentLinkResponse;
import com.dietitian.models.consultationmodels.ConsultationPlan;
import com.dietitian.models.consultationmodels.ConsultationPlanPayment;
import com.dietitian.service.consultationservice.ConsultationPlanService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/consultation-plans")
public class ConsultationPlanController {

    private final ConsultationPlanService service;

    public ConsultationPlanController(ConsultationPlanService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<ConsultationPlan>> getPlans() {
        return ResponseEntity.ok(service.getActivePlans());
    }

    @PostMapping
    public ResponseEntity<ConsultationPlan> createCustomPlan(
            @Valid @RequestBody CreateConsultationPlanRequest request
    ) {
        return ResponseEntity.ok(service.createCustomPlan(request));
    }

    @PostMapping("/bookings/{bookingId}/payment-link")
    public ResponseEntity<PaymentLinkResponse> createPaymentLink(
            @PathVariable @NonNull UUID bookingId,
            @RequestParam UUID planId
    ) {
        return ResponseEntity.ok(service.createPaymentLink(bookingId, planId));
    }

    @GetMapping("/bookings/{bookingId}/payment-links")
    public ResponseEntity<List<ConsultationPlanPayment>> getBookingPaymentLinks(
            @PathVariable UUID bookingId
    ) {
        return ResponseEntity.ok(service.getPaymentsForBooking(bookingId));
    }
}
