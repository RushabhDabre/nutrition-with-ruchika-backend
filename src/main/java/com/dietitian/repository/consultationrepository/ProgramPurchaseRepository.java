package com.dietitian.repository.consultationrepository;

import com.dietitian.models.consultationmodels.ProgramPurchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProgramPurchaseRepository extends JpaRepository<ProgramPurchase, UUID> {

    Optional<ProgramPurchase> findByRazorpayOrderId(String razorpayOrderId);

    List<ProgramPurchase> findByStatusOrderByCreatedAtDesc(ProgramPurchase.ProgramPurchaseStatus status);

    List<ProgramPurchase> findAllByOrderByCreatedAtDesc();
}
