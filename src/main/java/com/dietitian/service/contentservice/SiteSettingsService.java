package com.dietitian.service.contentservice;

import org.springframework.stereotype.Service;

import com.dietitian.repository.contentrepository.SiteSettingsRepository;
import com.dietitian.models.contentmodels.SiteSettings;

import java.time.LocalDateTime;

@Service
public class SiteSettingsService {

    private final SiteSettingsRepository repository;

    // Shown before Ruchika saves anything from the admin panel for the
    // first time, so the site never renders blank. Shape mirrors the
    // original siteData.js - keep this in sync with SiteContentEditor.js
    // and SiteContentContext.js's fallback if you add new fields.
    private static final String DEFAULT_CONTENT = """
            {
              "contact": {
                "whatsappNumber": "919876543210",
                "instagramHandle": "@nutritionwithruchika",
                "instagramUrl": "https://instagram.com/nutritionwithruchika",
                "email": "ruchika@nutritionwithruchika.com",
                "officeHours": "Mon-Sat: 10 AM - 6 PM IST"
              },
              "hero": {
                "headline": "Eat Better. Feel Better.",
                "headlineHighlight": "Live Better.",
                "tagline": "Personalized, science-backed nutrition plans that fit your lifestyle - not the other way around.",
                "videoUrl": ""
              },
              "about": {
                "intro": "I'm a certified nutritionist and dietitian passionate about helping people build a healthy relationship with food.",
                "background": "Over 8 years of clinical and private practice experience, working with 500+ clients.",
                "photoUrl": ""
              },
              "consultationFeeInr": 99
            }
            """;

    public SiteSettingsService(SiteSettingsRepository repository) {
        this.repository = repository;
    }

    public String getContent() {
        return repository.findById(1)
                .map(SiteSettings::getContentJson)
                .orElse(DEFAULT_CONTENT);
    }

    public String updateContent(String newContentJson) {
        SiteSettings settings = repository.findById(1).orElseGet(SiteSettings::new);
        settings.setId(1);
        settings.setContentJson(newContentJson);
        settings.setUpdatedAt(LocalDateTime.now());
        repository.save(settings);
        return settings.getContentJson();
    }
}
