package com.dietitian.repository.contentrepository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.dietitian.models.contentmodels.Banner;
import com.dietitian.models.contentmodels.BannerDisplayType;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface BannerRepository extends JpaRepository<Banner, UUID> {

    @Query("SELECT b FROM Banner b WHERE b.active = true " +
           "AND (b.startDate IS NULL OR b.startDate <= :today) " +
           "AND (b.endDate IS NULL OR b.endDate >= :today) " +
           "ORDER BY b.createdAt DESC")
    List<Banner> findCurrentlyActive(@Param("today") LocalDate today);

    List<Banner> findByDisplayType(BannerDisplayType displayType);
}
