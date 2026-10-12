package com.dietitian.repository.documentrepository;

import com.dietitian.models.documentmodels.ClientDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ClientDocumentRepository extends JpaRepository<ClientDocument, UUID> {

    List<ClientDocument> findByBookingIdOrderByCreatedAtDesc(UUID bookingId);

    List<ClientDocument> findByClientEmailOrderByCreatedAtDesc(String clientEmail);
}
