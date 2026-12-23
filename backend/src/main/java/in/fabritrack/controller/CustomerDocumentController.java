package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.ProjectRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/customer/projects/{projectId}/documents")
@ConditionalOnProperty(name = "fabritrack.aws.s3.enabled", havingValue = "true")
public class CustomerDocumentController {
    private static final long MAX_FILE_BYTES = 10 * 1024 * 1024;
    private static final Map<String,String> ALLOWED_TYPES = Map.of(
        "application/pdf", "pdf", "image/png", "png", "image/jpeg", "jpg");
    private final S3Presigner presigner;
    private final ProjectRepository projects;
    private final CustomerRepository customers;
    private final String bucket;

    public CustomerDocumentController(S3Presigner presigner, ProjectRepository projects,
            CustomerRepository customers, @Value("${FABRITRACK_DOCUMENTS_BUCKET}") String bucket) {
        this.presigner = presigner; this.projects = projects; this.customers = customers; this.bucket = bucket;
    }

    @PostMapping("/upload-url")
    public Map<String,Object> createUploadUrl(@PathVariable Long projectId,
            @RequestBody Map<String,Object> body, HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnProject(projectId, customerId);
        String contentType = String.valueOf(body.getOrDefault("contentType", "")).toLowerCase(Locale.ROOT);
        String extension = ALLOWED_TYPES.get(contentType);
        if (extension == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF, PNG and JPEG files are allowed");
        Object sizeValue = body.get("sizeBytes");
        if (!(sizeValue instanceof Number) || ((Number) sizeValue).longValue() < 1 || ((Number) sizeValue).longValue() > MAX_FILE_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File size must be between 1 byte and 10 MB");
        String key = "customers/" + customerId + "/projects/" + projectId + "/" + UUID.randomUUID() + "." + extension;
        PutObjectRequest put = PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).contentLength(((Number) sizeValue).longValue()).build();
        String url = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(5)).putObjectRequest(put).build()).url().toString();
        return Map.of("uploadUrl", url, "objectKey", key, "expiresInSeconds", 300);
    }

    @PostMapping("/download-url")
    public Map<String,Object> createDownloadUrl(@PathVariable Long projectId,
            @RequestBody Map<String,String> body, HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnProject(projectId, customerId);
        String key = body.getOrDefault("objectKey", "");
        String prefix = "customers/" + customerId + "/projects/" + projectId + "/";
        if (!key.startsWith(prefix) || key.contains("..") || key.length() > 300)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
        GetObjectRequest get = GetObjectRequest.builder().bucket(bucket).key(key).build();
        String url = presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(5)).getObjectRequest(get).build()).url().toString();
        return Map.of("downloadUrl", url, "expiresInSeconds", 300);
    }

    private void requireOwnProject(Long projectId, Long customerId) {
        Project project = projects.findById(projectId).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
        if (!customerId.equals(project.customerId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found");
    }

    private Long currentCustomerId(HttpSession session) {
        Object id = session.getAttribute("FABRITRACK_CUSTOMER_ID");
        if (!(id instanceof Long customerId) || !customers.existsById(customerId))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to your customer account");
        return customerId;
    }
}
