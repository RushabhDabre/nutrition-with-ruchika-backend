package com.dietitian.controller.contentcontroller;

import com.dietitian.service.contentservice.BannerService;
import com.dietitian.models.contentmodels.Banner;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class BannerController {

    private final BannerService service;

    public BannerController(BannerService service) {
        this.service = service;
    }

    /** Public - only banners that are active AND within their date window, if set. */
    @GetMapping("/banners")
    public ResponseEntity<List<Banner>> getPublicBanners() {
        return ResponseEntity.ok(service.getActiveBanners());
    }

    @GetMapping("/admin/banners")
    public ResponseEntity<List<Banner>> getAllForAdmin() {
        return ResponseEntity.ok(service.getAllForAdmin());
    }

    @PostMapping("/admin/banners")
    public ResponseEntity<Banner> create(@RequestBody Banner banner) {
        return ResponseEntity.ok(service.create(banner));
    }

    @PutMapping("/admin/banners/{id}")
    public ResponseEntity<Banner> update(@PathVariable UUID id, @RequestBody Banner banner) {
        return ResponseEntity.ok(service.update(id, banner));
    }

    @PostMapping("/admin/banners/{id}/activate")
    public ResponseEntity<Banner> activate(@PathVariable UUID id) {
        return ResponseEntity.ok(service.activateBanner(id));
    }

    @PostMapping("/admin/banners/{id}/deactivate")
    public ResponseEntity<Banner> deactivate(@PathVariable UUID id) {
        return ResponseEntity.ok(service.deactivateBanner(id));
    }

    @DeleteMapping("/admin/banners/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
