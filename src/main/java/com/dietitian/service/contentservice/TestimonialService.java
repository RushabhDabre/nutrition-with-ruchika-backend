package com.dietitian.service.contentservice;

import org.springframework.stereotype.Service;

import com.dietitian.repository.contentrepository.TestimonialRepository;
import com.dietitian.models.contentmodels.Testimonial;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class TestimonialService {

    private final TestimonialRepository repository;

    public TestimonialService(TestimonialRepository repository) {
        this.repository = repository;
    }

    public List<Testimonial> getActiveTestimonials() {
        return repository.findByActiveTrueOrderByDisplayOrderAsc();
    }

    public List<Testimonial> getAllForAdmin() {
        return repository.findAll();
    }

    public Testimonial create(Testimonial testimonial) {
        testimonial.setId(null); // guard against a client-supplied id colliding
        return repository.save(testimonial);
    }

    public Testimonial update(UUID id, Testimonial updated) {
        Testimonial existing = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Testimonial not found"));
        existing.setType(updated.getType());
        existing.setClientName(updated.getClientName());
        existing.setTag(updated.getTag());
        existing.setTextContent(updated.getTextContent());
        existing.setMediaUrl(updated.getMediaUrl());
        existing.setRating(updated.getRating());
        existing.setDisplayOrder(updated.getDisplayOrder());
        existing.setActive(updated.getActive());
        return repository.save(existing);
    }

    public void delete(UUID id) {
        repository.deleteById(id);
    }
}
