package com.dietitian.repository.consultationrepository;

import com.dietitian.models.consultationmodels.ConsultationPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsultationPlanRepository extends JpaRepository<ConsultationPlan, UUID> {
    List<ConsultationPlan> findByActiveTrueOrderByDisplayOrderAscNameAsc();
    boolean existsByNameIgnoreCase(String name);
    Optional<ConsultationPlan> findByIdAndActiveTrue(UUID id);
}
