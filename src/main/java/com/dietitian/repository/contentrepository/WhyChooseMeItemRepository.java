package com.dietitian.repository.contentrepository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.dietitian.models.contentmodels.WhyChooseMeItem;

import java.util.List;
import java.util.UUID;

public interface WhyChooseMeItemRepository extends JpaRepository<WhyChooseMeItem, UUID> {
    List<WhyChooseMeItem> findByActiveTrueOrderByDisplayOrderAsc();
}
