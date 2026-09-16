package com.dietitian.repository.contentrepository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.dietitian.models.contentmodels.ServiceOffering;

import java.util.List;
import java.util.UUID;

public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, UUID> {
    List<ServiceOffering> findByActiveTrueOrderByDisplayOrderAsc();
}
