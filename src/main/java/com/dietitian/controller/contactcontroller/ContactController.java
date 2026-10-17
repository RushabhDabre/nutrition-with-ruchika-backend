package com.dietitian.controller.contactcontroller;

import com.dietitian.dto.ContactMessageRequest;
import com.dietitian.service.contactservice.ContactService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class ContactController {

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    @PostMapping("/contact")
    public ResponseEntity<Map<String, Object>> submitContactMessage(
            @Valid @RequestBody ContactMessageRequest request
    ) {
        contactService.handleInquiry(request);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Thank you for reaching out! Ruchika has received your message and will respond shortly."
        ));
    }

    @org.springframework.web.bind.annotation.GetMapping("/admin/inquiries")
    public ResponseEntity<java.util.List<com.dietitian.models.contactmodels.ContactInquiry>> getInquiries() {
        return ResponseEntity.ok(contactService.getAllInquiries());
    }
}
