package in.fabritrack.controller;

import in.fabritrack.model.Enquiry;
import in.fabritrack.model.EnquiryDocument;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.EnquiryDocumentRepository;
import in.fabritrack.repo.EnquiryRepository;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerEnquiryDocumentControllerTest {
    private S3Presigner presigner;
    private S3Client s3;
    private EnquiryRepository enquiries;
    private EnquiryDocumentRepository documents;
    private CustomerRepository customers;
    private HttpSession session;
    private CustomerEnquiryDocumentController controller;

    @BeforeEach
    void setUp() {
        presigner = mock(S3Presigner.class);
        s3 = mock(S3Client.class);
        enquiries = mock(EnquiryRepository.class);
        documents = mock(EnquiryDocumentRepository.class);
        customers = mock(CustomerRepository.class);
        session = mock(HttpSession.class);
        controller = new CustomerEnquiryDocumentController(
            presigner, s3, enquiries, documents, customers, "private-docs");
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(41L);
        when(customers.existsById(41L)).thenReturn(true);
        Enquiry enquiry = new Enquiry();
        enquiry.id = 9L;
        enquiry.customerId = 41L;
        when(enquiries.findById(9L)).thenReturn(Optional.of(enquiry));
    }

    @Test
    void rejectsUnauthenticatedCustomer() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(null);
        var error = assertThrows(ResponseStatusException.class,
            () -> controller.listOwnDrawings(9L, session));
        assertEquals(401, error.getStatusCode().value());
        verifyNoInteractions(documents);
    }

    @Test
    void customerCannotAccessAnotherCustomersEnquiry() {
        Enquiry other = new Enquiry();
        other.id = 9L;
        other.customerId = 99L;
        when(enquiries.findById(9L)).thenReturn(Optional.of(other));
        var error = assertThrows(ResponseStatusException.class,
            () -> controller.listOwnDrawings(9L, session));
        assertEquals(404, error.getStatusCode().value());
        verifyNoInteractions(documents);
    }

    @Test
    void rejectsUnsupportedMimeTypeBeforeCreatingUpload() {
        var error = assertThrows(ResponseStatusException.class,
            () -> controller.createUploadUrl(9L,
                java.util.Map.of("contentType", "application/zip", "sizeBytes", 1000, "fileName", "drawing.zip"),
                session));
        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(documents, presigner);
    }

    @Test
    void rejectsFilesLargerThanTenMegabytes() {
        var error = assertThrows(ResponseStatusException.class,
            () -> controller.createUploadUrl(9L,
                java.util.Map.of("contentType", "application/pdf", "sizeBytes", 10 * 1024 * 1024 + 1,
                    "fileName", "drawing.pdf"), session));
        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(documents, presigner);
    }

    @Test
    void completionVerifiesPdfSignatureBeforeMakingDrawingAvailable() {
        EnquiryDocument document = pendingPdf();
        when(documents.findByIdAndEnquiryIdAndCustomerId(12L, 9L, 41L)).thenReturn(Optional.of(document));
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
            .thenReturn(HeadObjectResponse.builder().contentLength(8L).contentType("application/pdf").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
            .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                new byte[] {0x25,0x50,0x44,0x46,0x2D,0x31,0x2E,0x37}));

        var result = controller.completeUpload(9L, 12L, session);

        assertTrue(document.verified);
        assertNotNull(document.verifiedAt);
        assertEquals(12L, result.get("documentId"));
        assertTrue(document.objectKey.startsWith("verified/customers/41/enquiries/9/"));
        verify(s3).copyObject(any(software.amazon.awssdk.services.s3.model.CopyObjectRequest.class));
        verify(s3).deleteObject(any(software.amazon.awssdk.services.s3.model.DeleteObjectRequest.class));
        verify(documents).save(document);
    }

    @Test
    void completionRejectsPdfWithInvalidFileSignature() {
        EnquiryDocument document = pendingPdf();
        when(documents.findByIdAndEnquiryIdAndCustomerId(12L, 9L, 41L)).thenReturn(Optional.of(document));
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
            .thenReturn(HeadObjectResponse.builder().contentLength(8L).contentType("application/pdf").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
            .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                new byte[] {0x4D,0x5A,0x00,0x00,0x00,0x00,0x00,0x00}));

        var error = assertThrows(ResponseStatusException.class,
            () -> controller.completeUpload(9L, 12L, session));

        assertEquals(400, error.getStatusCode().value());
        assertFalse(document.verified);
        verify(s3, never()).copyObject(any(software.amazon.awssdk.services.s3.model.CopyObjectRequest.class));
        verify(s3, never()).deleteObject(any(software.amazon.awssdk.services.s3.model.DeleteObjectRequest.class));
        verify(documents, never()).save(document);
    }

    private EnquiryDocument pendingPdf() {
        EnquiryDocument document = new EnquiryDocument();
        document.id = 12L;
        document.customerId = 41L;
        document.enquiryId = 9L;
        document.objectKey = "customers/41/enquiries/9/random.pdf";
        document.originalFileName = "drawing.pdf";
        document.contentType = "application/pdf";
        document.expectedSizeBytes = 8L;
        return document;
    }

    @Test
    void listsOnlyVerifiedDocumentsForSignedInCustomerAndEnquiry() {
        EnquiryDocument document = new EnquiryDocument();
        document.id = 12L;
        document.customerId = 41L;
        document.enquiryId = 9L;
        document.originalFileName = "drawing.pdf";
        document.contentType = "application/pdf";
        document.expectedSizeBytes = 2048;
        document.verified = true;
        when(documents.findByEnquiryIdAndCustomerIdAndVerifiedTrueOrderByCreatedAtDesc(9L, 41L))
            .thenReturn(List.of(document));
        var result = controller.listOwnDrawings(9L, session);
        assertEquals(1, result.size());
        assertEquals(12L, result.get(0).get("documentId"));
        assertEquals("drawing.pdf", result.get(0).get("fileName"));
    }
}
