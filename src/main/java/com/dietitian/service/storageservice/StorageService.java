package com.dietitian.service.storageservice;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Slf4j
@Service
public class StorageService {

    @Value("${app.storage.s3.enabled:false}")
    private boolean s3Enabled;

    @Value("${app.storage.s3.endpoint:}")
    private String endpoint;

    @Value("${app.storage.s3.access-key:}")
    private String accessKey;

    @Value("${app.storage.s3.secret-key:}")
    private String secretKey;

    @Value("${app.storage.s3.bucket-name:nutritionwithruchika}")
    private String bucketName;

    @Value("${app.storage.s3.public-url-prefix:}")
    private String publicUrlPrefix;

    private S3Client s3Client;
    private final Path localUploadDir = Paths.get("uploads", "documents");

    @PostConstruct
    public void init() {
        if (s3Enabled && accessKey != null && !accessKey.isBlank() && secretKey != null && !secretKey.isBlank()) {
            try {
                var builder = S3Client.builder()
                        .credentialsProvider(StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKey, secretKey)
                        ))
                        .region(Region.of("auto"))
                        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());

                if (endpoint != null && !endpoint.isBlank()) {
                    builder.endpointOverride(URI.create(endpoint));
                }

                this.s3Client = builder.build();
                log.info("Initialized S3/Cloudflare R2 Storage client for bucket: {}", bucketName);
            } catch (Exception e) {
                log.error("Failed to initialize S3/R2 client. Falling back to local storage: {}", e.getMessage());
                this.s3Client = null;
            }
        } else {
            log.info("S3 storage not enabled or credentials not provided. Using local disk storage in ./uploads/documents");
            try {
                Files.createDirectories(localUploadDir);
            } catch (IOException e) {
                log.error("Failed to create local upload directory: {}", e.getMessage());
            }
        }
    }

    public record UploadResult(String storagePath, String fileUrl) {}

    public UploadResult upload(MultipartFile file, String folderPrefix) throws IOException {
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document";
        String cleanName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String uniqueKey = folderPrefix + "/" + UUID.randomUUID() + "-" + cleanName;
        String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";

        if (s3Client != null) {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(uniqueKey)
                    .contentType(contentType)
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));

            String fileUrl;
            if (publicUrlPrefix != null && !publicUrlPrefix.isBlank()) {
                fileUrl = publicUrlPrefix.replaceAll("/+$", "") + "/" + uniqueKey;
            } else if (endpoint != null && !endpoint.isBlank()) {
                fileUrl = endpoint.replaceAll("/+$", "") + "/" + bucketName + "/" + uniqueKey;
            } else {
                fileUrl = "https://" + bucketName + ".s3.amazonaws.com/" + uniqueKey;
            }

            return new UploadResult(uniqueKey, fileUrl);
        } else {
            // Local development fallback
            Files.createDirectories(localUploadDir);
            Path targetPath = localUploadDir.resolve(UUID.randomUUID() + "-" + cleanName);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            String localKey = targetPath.getFileName().toString();
            String fileUrl = "/api/uploads/documents/" + localKey;
            return new UploadResult(localKey, fileUrl);
        }
    }

    public void delete(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) return;

        if (s3Client != null) {
            try {
                DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                        .bucket(bucketName)
                        .key(storagePath)
                        .build();
                s3Client.deleteObject(deleteRequest);
            } catch (Exception e) {
                log.warn("Failed to delete S3/R2 object: {}", storagePath, e);
            }
        } else {
            try {
                Path path = localUploadDir.resolve(storagePath);
                Files.deleteIfExists(path);
            } catch (Exception e) {
                log.warn("Failed to delete local file: {}", storagePath, e);
            }
        }
    }

    public Resource loadAsResource(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) return null;
        try {
            Path path = localUploadDir.resolve(storagePath);
            if (Files.exists(path)) {
                return new FileSystemResource(path);
            }
            Path altPath = Paths.get("uploads").resolve(storagePath);
            if (Files.exists(altPath)) {
                return new FileSystemResource(altPath);
            }
        } catch (Exception e) {
            log.error("Could not load local resource for path: {}", storagePath, e);
        }
        return null;
    }
}
