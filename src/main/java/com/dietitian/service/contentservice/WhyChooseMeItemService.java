package com.dietitian.service.contentservice;

import org.springframework.stereotype.Service;

import com.dietitian.repository.contentrepository.WhyChooseMeItemRepository;
import com.dietitian.models.contentmodels.WhyChooseMeItem;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class WhyChooseMeItemService {

    private final WhyChooseMeItemRepository repository;

    public WhyChooseMeItemService(WhyChooseMeItemRepository repository) {
        this.repository = repository;
    }

    public List<WhyChooseMeItem> getActive() {
        return repository.findByActiveTrueOrderByDisplayOrderAsc();
    }

    public List<WhyChooseMeItem> getAllForAdmin() {
        return repository.findAll();
    }

    public WhyChooseMeItem create(WhyChooseMeItem item) {
        item.setId(null);
        return repository.save(item);
    }

    public WhyChooseMeItem update(UUID id, WhyChooseMeItem updated) {
        WhyChooseMeItem existing = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Item not found"));
        existing.setIcon(updated.getIcon());
        existing.setTitle(updated.getTitle());
        existing.setText(updated.getText());
        existing.setDisplayOrder(updated.getDisplayOrder());
        existing.setActive(updated.getActive());
        return repository.save(existing);
    }

    public void delete(UUID id) {
        repository.deleteById(id);
    }
}
