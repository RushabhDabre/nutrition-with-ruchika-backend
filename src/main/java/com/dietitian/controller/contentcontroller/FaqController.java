package com.dietitian.controller.contentcontroller;

import com.dietitian.service.contentservice.FaqService;
import com.dietitian.models.contentmodels.Faq;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class FaqController {

    private final FaqService service;

    public FaqController(FaqService service) {
        this.service = service;
    }

    @GetMapping("/faqs")
    public ResponseEntity<List<Faq>> getPublic() {
        return ResponseEntity.ok(service.getActive());
    }

    @GetMapping("/admin/faqs")
    public ResponseEntity<List<Faq>> getAllForAdmin() {
        return ResponseEntity.ok(service.getAllForAdmin());
    }

    @PostMapping("/admin/faqs")
    public ResponseEntity<Faq> create(@RequestBody Faq item) {
        return ResponseEntity.ok(service.create(item));
    }

    @PutMapping("/admin/faqs/{id}")
    public ResponseEntity<Faq> update(@PathVariable UUID id, @RequestBody Faq item) {
        return ResponseEntity.ok(service.update(id, item));
    }

    @DeleteMapping("/admin/faqs/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
