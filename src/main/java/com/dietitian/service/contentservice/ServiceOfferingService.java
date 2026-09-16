package com.dietitian.service.contentservice;

import org.springframework.stereotype.Service;

import com.dietitian.repository.contentrepository.ServiceOfferingRepository;
import com.dietitian.models.contentmodels.ServiceOffering;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class ServiceOfferingService {

    private final ServiceOfferingRepository repository;

    public ServiceOfferingService(ServiceOfferingRepository repository) {
        this.repository = repository;
    }

    public List<ServiceOffering> getActive() {
        return repository.findByActiveTrueOrderByDisplayOrderAsc();
    }

    public List<ServiceOffering> getAllForAdmin() {
        return repository.findAll();
    }

    public ServiceOffering create(ServiceOffering item) {
        item.setId(null);
        return repository.save(item);
    }

    public ServiceOffering update(UUID id, ServiceOffering updated) {
        ServiceOffering existing = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Service not found"));
        existing.setIcon(updated.getIcon());
        existing.setTitle(updated.getTitle());
        existing.setText(updated.getText());
        existing.setTags(updated.getTags());
        existing.setDisplayOrder(updated.getDisplayOrder());
        existing.setActive(updated.getActive());
        return repository.save(existing);
    }

    public void delete(UUID id) {
        repository.deleteById(id);
    }
}
