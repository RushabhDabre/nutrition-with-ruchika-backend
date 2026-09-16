package com.dietitian.service.contentservice;

import com.dietitian.repository.contentrepository.BannerRepository;
import com.dietitian.models.contentmodels.Banner;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class BannerService {

    private final BannerRepository repository;

    public BannerService(BannerRepository repository) {
        this.repository = repository;
    }

    public List<Banner> getActiveBanners() {
        return repository.findCurrentlyActive(LocalDate.now());
    }

    public List<Banner> getAllForAdmin() {
        return repository.findAll();
    }

    public Banner create(Banner banner) {
        banner.setId(null);
        return repository.save(banner);
    }

    public Banner update(UUID id, Banner updated) {
        Banner existing = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Banner not found"));
        existing.setTitle(updated.getTitle());
        existing.setImageUrl(updated.getImageUrl());
        existing.setLinkUrl(updated.getLinkUrl());
        existing.setStartDate(updated.getStartDate());
        existing.setEndDate(updated.getEndDate());
        existing.setDisplayOrder(updated.getDisplayOrder());
        existing.setActive(updated.getActive());
        return repository.save(existing);
    }

    public void delete(UUID id) {
        repository.deleteById(id);
    }
}
