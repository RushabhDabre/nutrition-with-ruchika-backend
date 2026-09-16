package com.dietitian.controller.contentcontroller;

import com.dietitian.service.contentservice.WhyChooseMeItemService;
import com.dietitian.models.contentmodels.WhyChooseMeItem;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class WhyChooseMeItemController {

    private final WhyChooseMeItemService service;

    public WhyChooseMeItemController(WhyChooseMeItemService service) {
        this.service = service;
    }

    @GetMapping("/why-choose-me")
    public ResponseEntity<List<WhyChooseMeItem>> getPublic() {
        return ResponseEntity.ok(service.getActive());
    }

    @GetMapping("/admin/why-choose-me")
    public ResponseEntity<List<WhyChooseMeItem>> getAllForAdmin() {
        return ResponseEntity.ok(service.getAllForAdmin());
    }

    @PostMapping("/admin/why-choose-me")
    public ResponseEntity<WhyChooseMeItem> create(@RequestBody WhyChooseMeItem item) {
        return ResponseEntity.ok(service.create(item));
    }

    @PutMapping("/admin/why-choose-me/{id}")
    public ResponseEntity<WhyChooseMeItem> update(@PathVariable UUID id, @RequestBody WhyChooseMeItem item) {
        return ResponseEntity.ok(service.update(id, item));
    }

    @DeleteMapping("/admin/why-choose-me/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
