package com.dietitian.controller.contentcontroller;

import com.dietitian.service.contentservice.ServiceOfferingService;
import com.dietitian.models.contentmodels.ServiceOffering;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ServiceOfferingController {

    private final ServiceOfferingService service;

    public ServiceOfferingController(ServiceOfferingService service) {
        this.service = service;
    }

    @GetMapping("/services")
    public ResponseEntity<List<ServiceOffering>> getPublic() {
        return ResponseEntity.ok(service.getActive());
    }

    @GetMapping("/admin/services")
    public ResponseEntity<List<ServiceOffering>> getAllForAdmin() {
        return ResponseEntity.ok(service.getAllForAdmin());
    }

    @PostMapping("/admin/services")
    public ResponseEntity<ServiceOffering> create(@RequestBody ServiceOffering item) {
        return ResponseEntity.ok(service.create(item));
    }

    @PutMapping("/admin/services/{id}")
    public ResponseEntity<ServiceOffering> update(@PathVariable UUID id, @RequestBody ServiceOffering item) {
        return ResponseEntity.ok(service.update(id, item));
    }

    @DeleteMapping("/admin/services/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
