package com.dietitian.repository.contentrepository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.dietitian.models.contentmodels.HelpArea;

import java.util.List;
import java.util.UUID;

public interface HelpAreaRepository extends JpaRepository<HelpArea, UUID> {
    List<HelpArea> findByActiveTrueOrderByDisplayOrderAsc();
}
