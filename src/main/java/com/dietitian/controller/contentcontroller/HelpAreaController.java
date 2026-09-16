package com.dietitian.controller.contentcontroller;

import com.dietitian.service.contentservice.HelpAreaService;
import com.dietitian.models.contentmodels.HelpArea;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class HelpAreaController {

    private final HelpAreaService service;

    public HelpAreaController(HelpAreaService service) {
        this.service = service;
    }

    @GetMapping("/help-areas")
    public ResponseEntity<List<HelpArea>> getPublic() {
        return ResponseEntity.ok(service.getActive());
    }

    @GetMapping("/admin/help-areas")
    public ResponseEntity<List<HelpArea>> getAllForAdmin() {
        return ResponseEntity.ok(service.getAllForAdmin());
    }

    @PostMapping("/admin/help-areas")
    public ResponseEntity<HelpArea> create(@RequestBody HelpArea item) {
        return ResponseEntity.ok(service.create(item));
    }

    @PutMapping("/admin/help-areas/{id}")
    public ResponseEntity<HelpArea> update(@PathVariable UUID id, @RequestBody HelpArea item) {
        return ResponseEntity.ok(service.update(id, item));
    }

    @DeleteMapping("/admin/help-areas/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
