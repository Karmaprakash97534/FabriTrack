package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectDocument;
import in.fabritrack.model.DocumentScanStatus;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.ProjectDocumentRepository;
import in.fabritrack.repo.ProjectRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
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
    private final S3Client s3;
    private final ProjectRepository projects;
    private final ProjectDocumentRepository documents;
    private final CustomerRepository customers;
    private final String bucket;

    public CustomerDocumentController(S3Presigner presigner, S3Client s3, ProjectRepository projects,
            ProjectDocumentRepository documents, CustomerRepository customers,
            @Value("${FABRITRACK_DOCUMENTS_BUCKET}") String bucket) {
        this.presigner = presigner;
        this.s3 = s3;
        this.projects = projects;
        this.documents = documents;
        this.customers = customers;
        this.bucket = bucket;
    }

    @PostMapping("/upload-url")
    public Map<String,Object> createUploadUrl(@PathVariable Long projectId,
            @RequestBody Map<String,Object> body, HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnProject(projectId, customerId);
        String contentType = String.valueOf(body.getOrDefault("contentType", "")).toLowerCase(Locale.ROOT);
        String extension = ALLOWED_TYPES.get(contentType);
        if (extension == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF, PNG and JPEG files are allowed");

        Long sizeBytes = parseSizeBytes(body.get("sizeBytes"));
        if (sizeBytes == null || sizeBytes < 1 || sizeBytes > MAX_FILE_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File size must be a whole number between 1 byte and 10 MB");

        String originalName = safeFileName(String.valueOf(body.getOrDefault("fileName", "document." + extension)));
        String key = "customers/" + customerId + "/projects/" + projectId + "/" + UUID.randomUUID() + "." + extension;
        ProjectDocument document = new ProjectDocument();
        document.customerId = customerId;
        document.projectId = projectId;
        document.objectKey = key;
        document.originalFileName = originalName;
        document.contentType = contentType;
        document.expectedSizeBytes = sizeBytes;
        document.scanStatus = DocumentScanStatus.PENDING_UPLOAD;
        documents.save(document);

        PutObjectRequest put = PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build();
        String url = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(5)).putObjectRequest(put).build()).url().toString();
        return Map.of("documentId", document.id, "uploadUrl", url, "objectKey", key,
                "requiredHeaders", Map.of("Content-Type", contentType), "expiresInSeconds", 300);
    }

    @PostMapping("/{documentId}/complete")
    public Map<String,Object> completeUpload(@PathVariable Long projectId, @PathVariable Long documentId,
            HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnProject(projectId, customerId);
        ProjectDocument document = documents.findByIdAndProjectIdAndCustomerId(documentId, projectId, customerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        if (isCompletionAlreadyProcessed(document.scanStatus)) {
            return documentSummary(document);
        }

        HeadObjectResponse head;
        try {
            head = s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(document.objectKey).build());
        } catch (software.amazon.awssdk.services.s3.model.S3Exception ex) {
            if (ex.statusCode() == 404)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Upload not found in storage");
            throw ex;
        }
        if (head.contentLength() == null || head.contentLength() != document.expectedSizeBytes
                || head.contentLength() > MAX_FILE_BYTES
                || !document.contentType.equalsIgnoreCase(head.contentType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Uploaded file size or content type does not match the upload request");
        }
        if (!hasValidFileSignature(document)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The uploaded file content does not match its declared file type");
        }
        // Signature validation is not malware scanning. Keep the document unavailable
        // until a trusted scanner explicitly transitions it to CLEAN.
        // Claim the transition atomically: concurrent completion requests may both
        // validate S3, but only one may move this row out of PENDING_UPLOAD.
        int claimed = documents.updateScanStatusIfCurrent(document.id,
                DocumentScanStatus.PENDING_UPLOAD, DocumentScanStatus.PENDING_SCAN);
        if (claimed == 1) {
            document.scanStatus = DocumentScanStatus.PENDING_SCAN;
            return documentSummary(document);
        }

        // Another request (or workflow) won the race. Return its current state
        // only when completion has already advanced; never overwrite that state.
        ProjectDocument current = documents.findByIdAndProjectIdAndCustomerId(documentId, projectId, customerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        if (isCompletionAlreadyProcessed(current.scanStatus)) {
            return documentSummary(current);
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Upload completion state changed; retry safely");
    }

    @GetMapping
    public List<Map<String,Object>> listDocuments(@PathVariable Long projectId, HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnProject(projectId, customerId);
        return documents.findByProjectIdAndCustomerIdAndScanStatusOrderByCreatedAtDesc(
                        projectId, customerId, DocumentScanStatus.CLEAN)
                .stream().map(this::documentSummary).toList();
    }

    @PostMapping("/{documentId}/download-url")
    public Map<String,Object> createDownloadUrl(@PathVariable Long projectId, @PathVariable Long documentId,
            HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnProject(projectId, customerId);
        ProjectDocument document = documents.findByIdAndProjectIdAndCustomerId(documentId, projectId, customerId)
                .filter(d -> d.scanStatus == DocumentScanStatus.CLEAN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        GetObjectRequest get = GetObjectRequest.builder().bucket(bucket).key(document.objectKey)
                .responseContentDisposition("attachment; filename=\"" + document.originalFileName + "\"")
                .build();
        String url = presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(5)).getObjectRequest(get).build()).url().toString();
        return Map.of("downloadUrl", url, "expiresInSeconds", 300);
    }

    private Long parseSizeBytes(Object value) {
        if (!(value instanceof Number number)) return null;
        try {
            return new BigDecimal(number.toString()).longValueExact();
        } catch (NumberFormatException | ArithmeticException ex) {
            return null;
        }
    }

    private boolean isCompletionAlreadyProcessed(DocumentScanStatus status) {
        return status == DocumentScanStatus.PENDING_SCAN
                || status == DocumentScanStatus.SCANNING
                || status == DocumentScanStatus.CLEAN
                || status == DocumentScanStatus.INFECTED
                || status == DocumentScanStatus.SCAN_FAILED
                || status == DocumentScanStatus.EXPIRED;
    }

    private boolean hasValidFileSignature(ProjectDocument document) {
        byte[] bytes = s3.getObjectAsBytes(GetObjectRequest.builder()
                .bucket(bucket).key(document.objectKey).range("bytes=0-7").build()).asByteArray();
        return switch (document.contentType) {
            case "application/pdf" -> startsWith(bytes, new byte[] {0x25, 0x50, 0x44, 0x46, 0x2D});
            case "image/png" -> startsWith(bytes,
                    new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
            case "image/jpeg" -> startsWith(bytes, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
            default -> false;
        };
    }

    private boolean startsWith(byte[] actual, byte[] signature) {
        if (actual == null || actual.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if (actual[i] != signature[i]) return false;
        }
        return true;
    }

    private Map<String,Object> documentSummary(ProjectDocument document) {
        return Map.of("documentId", document.id, "fileName", document.originalFileName,
                "contentType", document.contentType, "sizeBytes", document.expectedSizeBytes,
                "verified", document.scanStatus == DocumentScanStatus.CLEAN,
                "scanStatus", document.scanStatus == null ? "UNCLASSIFIED" : document.scanStatus.name(),
                "createdAt", document.createdAt.toString());
    }

    private String safeFileName(String value) {
        String cleaned = value.replaceAll("[\\\\/\\\\r\\\\n\\\\\\\"]", "_").trim();
        if (cleaned.isBlank()) cleaned = "document";
        return cleaned.substring(0, Math.min(cleaned.length(), 180));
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
