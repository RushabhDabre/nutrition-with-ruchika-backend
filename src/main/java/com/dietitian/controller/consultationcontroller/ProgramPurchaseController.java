package com.dietitian.controller.consultationcontroller;

import com.dietitian.dto.CreateOrderResponse;
import com.dietitian.dto.EnrollProgramRequest;
import com.dietitian.dto.VerifyPaymentRequest;
import com.dietitian.models.consultationmodels.ConsultationPlan;
import com.dietitian.models.consultationmodels.ProgramPurchase;
import com.dietitian.service.consultationservice.ProgramPurchaseService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class ProgramPurchaseController {

    private final ProgramPurchaseService service;

    public ProgramPurchaseController(ProgramPurchaseService service) {
        this.service = service;
    }

    @GetMapping("/api/programs")
    public ResponseEntity<List<ConsultationPlan>> getActivePrograms() {
        return ResponseEntity.ok(service.getActivePrograms());
    }

    @PostMapping("/api/programs/create-order")
    public ResponseEntity<CreateOrderResponse> createOrder(@Valid @RequestBody EnrollProgramRequest request) {
        return ResponseEntity.ok(service.createProgramOrder(request));
    }

    @PostMapping("/api/programs/verify-payment")
    public ResponseEntity<ProgramPurchase> verifyPayment(@Valid @RequestBody VerifyPaymentRequest request) {
        return ResponseEntity.ok(service.verifyProgramPayment(request));
    }

    @GetMapping("/api/admin/programs/purchases")
    public ResponseEntity<List<ProgramPurchase>> getPurchases() {
        return ResponseEntity.ok(service.getAllPurchases());
    }
}
