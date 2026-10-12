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
        if (Boolean.TRUE.equals(banner.getActive())) {
            deactivateOthersOfSameType(banner.getDisplayType(), null);
        }
        return repository.save(banner);
    }

    public Banner update(UUID id, Banner updated) {
        Banner existing = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Banner not found"));
        
        if (Boolean.TRUE.equals(updated.getActive())) {
            deactivateOthersOfSameType(updated.getDisplayType(), id);
        }

        existing.setTitle(updated.getTitle());
        existing.setSubtitle(updated.getSubtitle());
        existing.setImageUrl(updated.getImageUrl());
        existing.setLinkUrl(updated.getLinkUrl());
        existing.setButtonText(updated.getButtonText());
        existing.setDisplayType(updated.getDisplayType());
        existing.setPaymentRequired(updated.getPaymentRequired());
        existing.setPriceInr(updated.getPriceInr());
        existing.setStartDate(updated.getStartDate());
        existing.setEndDate(updated.getEndDate());
        existing.setDisplayOrder(updated.getDisplayOrder());
        existing.setActive(updated.getActive());
        return repository.save(existing);
    }

    public Banner activateBanner(UUID id) {
        Banner target = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Banner not found"));
        deactivateOthersOfSameType(target.getDisplayType(), id);
        target.setActive(true);
        return repository.save(target);
    }

    public Banner deactivateBanner(UUID id) {
        Banner target = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Banner not found"));
        target.setActive(false);
        return repository.save(target);
    }

    private void deactivateOthersOfSameType(com.dietitian.models.contentmodels.BannerDisplayType displayType, UUID currentId) {
        List<Banner> existingList = repository.findByDisplayType(displayType);
        for (Banner b : existingList) {
            if ((currentId == null || !b.getId().equals(currentId)) && Boolean.TRUE.equals(b.getActive())) {
                b.setActive(false);
                repository.save(b);
            }
        }
    }

    public void delete(UUID id) {
        repository.deleteById(id);
    }
}
