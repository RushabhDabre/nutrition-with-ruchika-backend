package com.dietitian.service.contentservice;

import org.springframework.stereotype.Service;

import com.dietitian.repository.contentrepository.HelpAreaRepository;
import com.dietitian.models.contentmodels.HelpArea;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class HelpAreaService {

    private final HelpAreaRepository repository;

    public HelpAreaService(HelpAreaRepository repository) {
        this.repository = repository;
    }

    public List<HelpArea> getActive() {
        return repository.findByActiveTrueOrderByDisplayOrderAsc();
    }

    public List<HelpArea> getAllForAdmin() {
        return repository.findAll();
    }

    public HelpArea create(HelpArea item) {
        item.setId(null);
        return repository.save(item);
    }

    public HelpArea update(UUID id, HelpArea updated) {
        HelpArea existing = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Help area not found"));
        existing.setIcon(updated.getIcon());
        existing.setName(updated.getName());
        existing.setDisplayOrder(updated.getDisplayOrder());
        existing.setActive(updated.getActive());
        return repository.save(existing);
    }

    public void delete(UUID id) {
        repository.deleteById(id);
    }
}
