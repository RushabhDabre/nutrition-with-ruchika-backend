package com.dietitian.repository.contentrepository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.dietitian.models.contentmodels.Faq;

import java.util.List;
import java.util.UUID;

public interface FaqRepository extends JpaRepository<Faq, UUID> {
    List<Faq> findByActiveTrueOrderByDisplayOrderAsc();
}
