package com.dietitian.controller.contentcontroller;

import com.dietitian.service.contentservice.SiteSettingsService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Returns/accepts raw JSON text directly (not wrapped in another JSON
 * envelope) - String return/param types make Spring use
 * StringHttpMessageConverter instead of Jackson, so the JSON passes
 * through byte-for-byte. This makes the endpoint a direct drop-in for
 * what the frontend used to import as static objects from siteData.js.
 */
@RestController
@RequestMapping("/api")
public class SiteSettingsController {

    private final SiteSettingsService service;

    public SiteSettingsController(SiteSettingsService service) {
        this.service = service;
    }

    @GetMapping(value = "/site-settings", produces = "application/json")
    public ResponseEntity<String> getSiteSettings() {
        return ResponseEntity.ok(service.getContent());
    }

    @PutMapping(value = "/admin/site-settings", consumes = "application/json", produces = "application/json")
    public ResponseEntity<String> updateSiteSettings(@RequestBody String contentJson) {
        return ResponseEntity.ok(service.updateContent(contentJson));
    }
}
