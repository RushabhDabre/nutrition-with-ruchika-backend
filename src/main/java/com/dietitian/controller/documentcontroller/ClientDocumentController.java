package com.dietitian.controller.documentcontroller;

import com.dietitian.models.documentmodels.ClientDocument;
import com.dietitian.service.documentservice.ClientDocumentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/admin/documents")
public class ClientDocumentController {

    private final ClientDocumentService documentService;

    public ClientDocumentController(ClientDocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<List<ClientDocument>> getDocumentsForBooking(@PathVariable UUID bookingId) {
        return ResponseEntity.ok(documentService.getDocumentsForBooking(bookingId));
    }

    @PostMapping("/booking/{bookingId}")
    public ResponseEntity<?> uploadDocument(
            @PathVariable UUID bookingId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "documentType", required = false) String documentType,
            @RequestParam(value = "notes", required = false) String notes
    ) {
        try {
            ClientDocument saved = documentService.uploadDocument(bookingId, file, documentType, notes);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            log.error("Failed to upload file for booking: {}", bookingId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to upload document: " + e.getMessage()));
        }
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<?> deleteDocument(@PathVariable UUID documentId) {
        try {
            documentService.deleteDocument(documentId);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{documentId}/view")
    public ResponseEntity<?> viewDocument(@PathVariable UUID documentId) {
        ClientDocument doc = documentService.getDocumentById(documentId)
                .orElse(null);

        if (doc == null) {
            return ResponseEntity.notFound().build();
        }

        // If it's a full remote URL (Cloudflare R2, AWS S3, etc.)
        if (doc.getFileUrl() != null && (doc.getFileUrl().startsWith("http://") || doc.getFileUrl().startsWith("https://"))) {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(doc.getFileUrl()))
                    .build();
        }

        // Local disk file
        Resource resource = documentService.loadDocumentResource(doc);
        if (resource == null || !resource.exists()) {
            return ResponseEntity.notFound().build();
        }

        String contentType = doc.getFileType();
        if (contentType == null || contentType.isBlank()) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + doc.getFileName() + "\"")
                .body(resource);
    }
}
