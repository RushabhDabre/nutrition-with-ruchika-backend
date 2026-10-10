package com.dietitian.repository.availabilityrepository;

import com.dietitian.models.availabilitymodels.DateOverride;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DateOverrideRepository extends JpaRepository<DateOverride, UUID> {
    Optional<DateOverride> findByDate(LocalDate date);
    List<DateOverride> findByDateBetweenOrderByDateAsc(LocalDate start, LocalDate end);
    void deleteByDate(LocalDate date);
}
