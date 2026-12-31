package in.fabritrack.controller;

import in.fabritrack.model.Enquiry;
import in.fabritrack.model.EnquiryDocument;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.EnquiryDocumentRepository;
import in.fabritrack.repo.EnquiryRepository;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.*;

@RestController
@RequestMapping("/api/customer/enquiries/{enquiryId}/documents")
@ConditionalOnProperty(name = "fabritrack.aws.s3.enabled", havingValue = "true")
public class CustomerEnquiryDocumentController {
    static final long MAX_FILE_BYTES = 10 * 1024 * 1024;
    static final Map<String,String> ALLOWED_TYPES = Map.of(
        "application/pdf", "pdf", "image/png", "png", "image/jpeg", "jpg");

    private final S3Presigner presigner;
    private final S3Client s3;
    private final EnquiryRepository enquiries;
    private final EnquiryDocumentRepository documents;
    private final CustomerRepository customers;
    private final String bucket;

    public CustomerEnquiryDocumentController(S3Presigner presigner, S3Client s3,
            EnquiryRepository enquiries, EnquiryDocumentRepository documents,
            CustomerRepository customers, @Value("${FABRITRACK_DOCUMENTS_BUCKET}") String bucket) {
        this.presigner = presigner;
        this.s3 = s3;
        this.enquiries = enquiries;
        this.documents = documents;
        this.customers = customers;
        this.bucket = bucket;
    }

    @PostMapping("/upload-url")
    public Map<String,Object> createUploadUrl(@PathVariable Long enquiryId,
            @RequestBody Map<String,Object> body, HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnEnquiry(enquiryId, customerId);
        String contentType = String.valueOf(body.getOrDefault("contentType", "")).toLowerCase(Locale.ROOT);
        String extension = ALLOWED_TYPES.get(contentType);
        if (extension == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF, PNG and JPEG drawings are allowed");
        Object sizeValue = body.get("sizeBytes");
        if (!(sizeValue instanceof Number) || ((Number) sizeValue).longValue() < 1
                || ((Number) sizeValue).longValue() > MAX_FILE_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Drawing size must be between 1 byte and 10 MB");

        String name = safeFileName(String.valueOf(body.getOrDefault("fileName", "drawing." + extension)));
        String key = "customers/" + customerId + "/enquiries/" + enquiryId + "/" + UUID.randomUUID() + "." + extension;
        EnquiryDocument document = new EnquiryDocument();
        document.customerId = customerId;
        document.enquiryId = enquiryId;
        document.objectKey = key;
        document.originalFileName = name;
        document.contentType = contentType;
        document.expectedSizeBytes = ((Number) sizeValue).longValue();
        documents.save(document);

        PutObjectRequest put = PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build();
        String url = presigner.presignPutObject(PutObjectPresignRequest.builder()
            .signatureDuration(Duration.ofMinutes(5)).putObjectRequest(put).build()).url().toString();
        return Map.of("documentId", document.id, "uploadUrl", url,
            "requiredHeaders", Map.of("Content-Type", contentType), "expiresInSeconds", 300);
    }

    @PostMapping("/{documentId}/complete")
    public Map<String,Object> completeUpload(@PathVariable Long enquiryId, @PathVariable Long documentId,
            HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnEnquiry(enquiryId, customerId);
        EnquiryDocument document = documents.findByIdAndEnquiryIdAndCustomerId(documentId, enquiryId, customerId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Drawing not found"));
        if (document.verified) return summary(document);
        HeadObjectResponse head;
        try {
            head = s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(document.objectKey).build());
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Drawing upload not found in storage");
            throw ex;
        }
        if (head.contentLength() == null || head.contentLength() != document.expectedSizeBytes
                || head.contentLength() > MAX_FILE_BYTES
                || !document.contentType.equalsIgnoreCase(head.contentType()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Drawing size or content type does not match the upload request");
        byte[] bytes = s3.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket)
            .key(document.objectKey).range("bytes=0-7").build()).asByteArray();
        if (!validSignature(bytes, document.contentType))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Drawing content does not match its declared file type");
        // The presigned PUT URL can remain usable until its five-minute expiry.
        // Promote the verified bytes to a fresh key so a later replay of that URL
        // cannot overwrite the object that customers/admins will download.
        String verifiedKey = "verified/customers/" + customerId + "/enquiries/" + enquiryId
            + "/" + UUID.randomUUID() + "." + ALLOWED_TYPES.get(document.contentType);
        s3.copyObject(CopyObjectRequest.builder()
            .sourceBucket(bucket).sourceKey(document.objectKey)
            .destinationBucket(bucket).destinationKey(verifiedKey)
            .metadataDirective(MetadataDirective.REPLACE)
            .contentType(document.contentType)
            .build());
        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(document.objectKey).build());
        document.objectKey = verifiedKey;
        document.verified = true;
        document.verifiedAt = LocalDateTime.now();
        documents.save(document);
        return summary(document);
    }

    @GetMapping
    public List<Map<String,Object>> listOwnDrawings(@PathVariable Long enquiryId, HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnEnquiry(enquiryId, customerId);
        return documents.findByEnquiryIdAndCustomerIdAndVerifiedTrueOrderByCreatedAtDesc(enquiryId, customerId)
            .stream().map(this::summary).toList();
    }

    @PostMapping("/{documentId}/download-url")
    public Map<String,Object> downloadOwnDrawing(@PathVariable Long enquiryId, @PathVariable Long documentId,
            HttpSession session) {
        Long customerId = currentCustomerId(session);
        requireOwnEnquiry(enquiryId, customerId);
        EnquiryDocument document = documents.findByIdAndEnquiryIdAndCustomerId(documentId, enquiryId, customerId)
            .filter(d -> d.verified)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Drawing not found"));
        return signedDownload(document);
    }

    Map<String,Object> signedDownload(EnquiryDocument document) {
        GetObjectRequest get = GetObjectRequest.builder().bucket(bucket).key(document.objectKey)
            .responseContentDisposition("attachment; filename=\"" + document.originalFileName + "\"").build();
        String url = presigner.presignGetObject(GetObjectPresignRequest.builder()
            .signatureDuration(Duration.ofMinutes(5)).getObjectRequest(get).build()).url().toString();
        return Map.of("downloadUrl", url, "expiresInSeconds", 300);
    }

    private boolean validSignature(byte[] b, String type) {
        if (b == null) return false;
        return switch (type) {
            case "application/pdf" -> startsWith(b, new byte[] {0x25,0x50,0x44,0x46,0x2D});
            case "image/png" -> startsWith(b, new byte[] {(byte)0x89,0x50,0x4E,0x47,0x0D,0x0A,0x1A,0x0A});
            case "image/jpeg" -> startsWith(b, new byte[] {(byte)0xFF,(byte)0xD8,(byte)0xFF});
            default -> false;
        };
    }
    private boolean startsWith(byte[] a, byte[] s) {
        if (a.length < s.length) return false;
        for (int i=0;i<s.length;i++) if (a[i] != s[i]) return false;
        return true;
    }
    private Map<String,Object> summary(EnquiryDocument d) {
        return Map.of("documentId",d.id,"fileName",d.originalFileName,"contentType",d.contentType,
            "sizeBytes",d.expectedSizeBytes,"verified",d.verified,"createdAt",d.createdAt.toString());
    }
    private String safeFileName(String value) {
        String cleaned = (value == null ? "drawing" : value)
            .replaceAll("[^A-Za-z0-9._ -]", "_")
            .replaceAll("^\\.+", "")
            .trim();
        if (cleaned.isBlank()) cleaned = "drawing";
        return cleaned.substring(0, Math.min(cleaned.length(), 180));
    }
    private void requireOwnEnquiry(Long enquiryId, Long customerId) {
        Enquiry enquiry=enquiries.findById(enquiryId).orElseThrow(
            ()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found"));
        if(enquiry.customerId==null || !customerId.equals(enquiry.customerId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found");
    }
    private Long currentCustomerId(HttpSession session) {
        Object id=session.getAttribute("FABRITRACK_CUSTOMER_ID");
        if(!(id instanceof Long customerId) || !customers.existsById(customerId))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please sign in to your customer account");
        return customerId;
    }
}
