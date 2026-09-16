package com.dietitian.controller.contentcontroller;

import com.dietitian.service.contentservice.TestimonialService;
import com.dietitian.models.contentmodels.Testimonial;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class TestimonialController {

    private final TestimonialService service;

    public TestimonialController(TestimonialService service) {
        this.service = service;
    }

    /** Public - powers the homepage carousel. Only active testimonials, in order. */
    @GetMapping("/testimonials")
    public ResponseEntity<List<Testimonial>> getPublicTestimonials() {
        return ResponseEntity.ok(service.getActiveTestimonials());
    }

    /** Admin-only - includes inactive ones too, so they can be re-enabled. */
    @GetMapping("/admin/testimonials")
    public ResponseEntity<List<Testimonial>> getAllForAdmin() {
        return ResponseEntity.ok(service.getAllForAdmin());
    }

    @PostMapping("/admin/testimonials")
    public ResponseEntity<Testimonial> create(@RequestBody Testimonial testimonial) {
        return ResponseEntity.ok(service.create(testimonial));
    }

    @PutMapping("/admin/testimonials/{id}")
    public ResponseEntity<Testimonial> update(@PathVariable UUID id, @RequestBody Testimonial testimonial) {
        return ResponseEntity.ok(service.update(id, testimonial));
    }

    @DeleteMapping("/admin/testimonials/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
