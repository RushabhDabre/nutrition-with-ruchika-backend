package com.dietitian.service.contentservice;

import org.springframework.stereotype.Service;

import com.dietitian.repository.contentrepository.FaqRepository;
import com.dietitian.models.contentmodels.Faq;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class FaqService {

    private final FaqRepository repository;

    public FaqService(FaqRepository repository) {
        this.repository = repository;
    }

    public List<Faq> getActive() {
        return repository.findByActiveTrueOrderByDisplayOrderAsc();
    }

    public List<Faq> getAllForAdmin() {
        return repository.findAll();
    }

    public Faq create(Faq item) {
        item.setId(null);
        return repository.save(item);
    }

    public Faq update(UUID id, Faq updated) {
        Faq existing = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("FAQ not found"));
        existing.setQuestion(updated.getQuestion());
        existing.setAnswer(updated.getAnswer());
        existing.setDisplayOrder(updated.getDisplayOrder());
        existing.setActive(updated.getActive());
        return repository.save(existing);
    }

    public void delete(UUID id) {
        repository.deleteById(id);
    }
}
