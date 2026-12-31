package in.fabritrack.controller;

import in.fabritrack.model.Enquiry;
import in.fabritrack.model.EnquiryDocument;
import in.fabritrack.repo.EnquiryDocumentRepository;
import in.fabritrack.repo.EnquiryRepository;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/enquiries/{enquiryId}/documents")
@ConditionalOnProperty(name = "fabritrack.aws.s3.enabled", havingValue = "true")
public class AdminEnquiryDocumentController {
    private final EnquiryRepository enquiries;
    private final EnquiryDocumentRepository documents;
    private final CustomerEnquiryDocumentController signer;

    public AdminEnquiryDocumentController(EnquiryRepository enquiries,
            EnquiryDocumentRepository documents, CustomerEnquiryDocumentController signer) {
        this.enquiries = enquiries;
        this.documents = documents;
        this.signer = signer;
    }

    @GetMapping
    public List<Map<String,Object>> listVerifiedDrawings(@PathVariable Long enquiryId) {
        requireEnquiry(enquiryId);
        return documents.findByEnquiryIdAndVerifiedTrueOrderByCreatedAtDesc(enquiryId).stream()
            .map(d -> Map.<String,Object>of("documentId",d.id,"fileName",d.originalFileName,
                "contentType",d.contentType,"sizeBytes",d.expectedSizeBytes,
                "createdAt",d.createdAt.toString())).toList();
    }

    @PostMapping("/{documentId}/download-url")
    public Map<String,Object> downloadDrawing(@PathVariable Long enquiryId, @PathVariable Long documentId) {
        requireEnquiry(enquiryId);
        EnquiryDocument document = documents.findByIdAndEnquiryIdAndCustomerId(documentId,enquiryId,
                documents.findById(documentId).map(d -> d.customerId).orElse(-1L))
            .filter(d -> d.verified)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Drawing not found"));
        return signer.signedDownload(document);
    }

    private void requireEnquiry(Long id) {
        if (!enquiries.existsById(id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found");
    }
}
