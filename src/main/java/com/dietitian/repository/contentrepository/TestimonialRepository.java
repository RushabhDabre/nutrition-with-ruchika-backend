package com.dietitian.repository.contentrepository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.dietitian.models.contentmodels.Testimonial;

import java.util.List;
import java.util.UUID;

public interface TestimonialRepository extends JpaRepository<Testimonial, UUID> {
    List<Testimonial> findByActiveTrueOrderByDisplayOrderAsc();
}
