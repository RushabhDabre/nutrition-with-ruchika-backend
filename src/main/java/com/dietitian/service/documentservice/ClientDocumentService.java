package com.dietitian.service.documentservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import com.dietitian.models.documentmodels.ClientDocument;
import com.dietitian.repository.bookingrepository.ConsultationBookingRepository;
import com.dietitian.repository.documentrepository.ClientDocumentRepository;
import com.dietitian.service.storageservice.StorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class ClientDocumentService {

    private final ClientDocumentRepository documentRepository;
    private final ConsultationBookingRepository bookingRepository;
    private final StorageService storageService;

    public ClientDocumentService(
            ClientDocumentRepository documentRepository,
            ConsultationBookingRepository bookingRepository,
            StorageService storageService
    ) {
        this.documentRepository = documentRepository;
        this.bookingRepository = bookingRepository;
        this.storageService = storageService;
    }

    public List<ClientDocument> getDocumentsForBooking(UUID bookingId) {
        return documentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId);
    }

    public List<ClientDocument> getDocumentsForClientEmail(String email) {
        return documentRepository.findByClientEmailOrderByCreatedAtDesc(email);
    }

    public java.util.Optional<ClientDocument> getDocumentById(UUID id) {
        return documentRepository.findById(id);
    }

    public org.springframework.core.io.Resource loadDocumentResource(ClientDocument doc) {
        return storageService.loadAsResource(doc.getStoragePath());
    }

    @Transactional
    public ClientDocument uploadDocument(UUID bookingId, MultipartFile file, String documentType, String notes) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File cannot be empty");
        }

        ConsultationBooking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found: " + bookingId));

        String emailFolder = booking.getEmail() != null ? booking.getEmail().replaceAll("[^a-zA-Z0-9.@_-]", "_") : "general";
        StorageService.UploadResult result = storageService.upload(file, "clients/" + emailFolder);

        ClientDocument doc = new ClientDocument();
        doc.setBookingId(bookingId);
        doc.setClientName(booking.getName());
        doc.setClientEmail(booking.getEmail());
        doc.setFileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "document");
        doc.setFileType(file.getContentType());
        doc.setFileSizeBytes(file.getSize());
        doc.setStoragePath(result.storagePath());
        doc.setFileUrl(result.fileUrl());
        doc.setDocumentType(documentType != null && !documentType.isBlank() ? documentType : "DIET_CHART");
        doc.setNotes(notes);

        return documentRepository.save(doc);
    }

    @Transactional
    public void deleteDocument(UUID documentId) {
        ClientDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));

        storageService.delete(doc.getStoragePath());
        documentRepository.delete(doc);
    }
}
