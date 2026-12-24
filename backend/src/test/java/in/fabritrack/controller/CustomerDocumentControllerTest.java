package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectDocument;
import in.fabritrack.model.DocumentScanStatus;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.ProjectDocumentRepository;
import in.fabritrack.repo.ProjectRepository;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import java.util.Optional;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerDocumentControllerTest {
    private S3Presigner presigner;
    private S3Client s3;
    private ProjectRepository projects;
    private ProjectDocumentRepository documents;
    private CustomerRepository customers;
    private HttpSession session;
    private CustomerDocumentController controller;

    @BeforeEach
    void setUp() {
        presigner = mock(S3Presigner.class);
        s3 = mock(S3Client.class);
        projects = mock(ProjectRepository.class);
        documents = mock(ProjectDocumentRepository.class);
        customers = mock(CustomerRepository.class);
        session = mock(HttpSession.class);
        controller = new CustomerDocumentController(presigner, s3, projects, documents, customers, "private-docs");
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(41L);
        when(customers.existsById(41L)).thenReturn(true);
        Project project = new Project();
        project.id = 9L;
        project.customerId = 41L;
        when(projects.findById(9L)).thenReturn(Optional.of(project));
    }

    @Test
    void completionVerifiesStoredSizeAndContentTypeThenClaimsState() {
        ProjectDocument doc = pendingDocument();
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(1);
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("application/pdf").build());

        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37}));

        var result = controller.completeUpload(9L, 7L, session);

        assertEquals(DocumentScanStatus.PENDING_SCAN, doc.scanStatus);
        assertFalse(doc.verified);
        assertEquals(7L, result.get("documentId"));
        verify(documents).updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN);
    }

    @Test
    void completionRejectsFileWithUnexpectedSize() {
        ProjectDocument doc = pendingDocument();
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(1);
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2047L).contentType("application/pdf").build());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.completeUpload(9L, 7L, session));

        assertEquals(400, error.getStatusCode().value());
        assertFalse(doc.verified);
        verify(documents, never()).save(doc);
    }

    @Test
    void completionRejectsContentWhoseMagicBytesDoNotMatchDeclaredType() {
        ProjectDocument doc = pendingDocument();
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(1);
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("application/pdf").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {0x4D, 0x5A, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00}));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.completeUpload(9L, 7L, session));

        assertEquals(400, error.getStatusCode().value());
        assertFalse(doc.verified);
        verify(documents, never()).save(doc);
    }

    @Test
    void completionAcceptsValidPngSignature() {
        ProjectDocument doc = pendingDocument();
        doc.contentType = "image/png";
        doc.originalFileName = "drawing.png";
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(1);
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("image/png").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}));

        controller.completeUpload(9L, 7L, session);

        assertEquals(DocumentScanStatus.PENDING_SCAN, doc.scanStatus);
        assertFalse(doc.verified);
        verify(documents).updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN);
    }

    @Test
    void completionAcceptsValidJpegSignature() {
        ProjectDocument doc = pendingDocument();
        doc.contentType = "image/jpeg";
        doc.originalFileName = "drawing.jpg";
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(1);
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("image/jpeg").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x00, 0x00, 0x00, 0x00}));

        controller.completeUpload(9L, 7L, session);

        assertEquals(DocumentScanStatus.PENDING_SCAN, doc.scanStatus);
        assertFalse(doc.verified);
        verify(documents).updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN);
    }

    @Test
    void customerCannotAccessAnotherCustomersProject() {
        Project otherProject = new Project();
        otherProject.id = 9L;
        otherProject.customerId = 99L;
        when(projects.findById(9L)).thenReturn(Optional.of(otherProject));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.listDocuments(9L, session));

        assertEquals(404, error.getStatusCode().value());
        verify(documents, never()).findByProjectIdAndCustomerIdAndScanStatusOrderByCreatedAtDesc(
                9L, 41L, DocumentScanStatus.CLEAN);
    }


    @Test
    void cleanDocumentCanReceiveShortLivedDownloadUrl() throws Exception {
        ProjectDocument doc = pendingDocument();
        doc.scanStatus = DocumentScanStatus.CLEAN;
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        var presigned = mock(software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest.class);
        when(presigned.url()).thenReturn(new java.net.URL("https://example.test/signed-download"));
        when(presigner.presignGetObject(any(
                software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class)))
                .thenReturn(presigned);

        var result = controller.createDownloadUrl(9L, 7L, session);

        assertEquals("https://example.test/signed-download", result.get("downloadUrl"));
        assertEquals(300, result.get("expiresInSeconds"));
        verify(presigner).presignGetObject(any(
                software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class));
    }

    @Test
    void downloadRejectsPendingScanEvenWhenLegacyVerifiedFlagIsTrue() {
        ProjectDocument doc = pendingDocument();
        doc.verified = true;
        doc.scanStatus = DocumentScanStatus.PENDING_SCAN;
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(1);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createDownloadUrl(9L, 7L, session));

        assertEquals(404, error.getStatusCode().value());
    }

    @Test
    void downloadRejectsLegacyDocumentWithNoScanClassification() {
        ProjectDocument doc = pendingDocument();
        doc.verified = true;
        doc.scanStatus = null;
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(1);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createDownloadUrl(9L, 7L, session));

        assertEquals(404, error.getStatusCode().value());
    }

    @Test
    void downloadRejectsExpiredDocument() {
        ProjectDocument doc = pendingDocument();
        doc.verified = true;
        doc.scanStatus = DocumentScanStatus.EXPIRED;
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L))
                .thenReturn(Optional.of(doc));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createDownloadUrl(9L, 7L, session));

        assertEquals(404, error.getStatusCode().value());
        verifyNoInteractions(presigner);
    }

    @Test
    void downloadRejectsInfectedAndFailedScanResults() {
        for (DocumentScanStatus status : new DocumentScanStatus[] {
                DocumentScanStatus.INFECTED, DocumentScanStatus.SCAN_FAILED }) {
            ProjectDocument doc = pendingDocument();
            doc.verified = true;
            doc.scanStatus = status;
            when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L))
                    .thenReturn(Optional.of(doc));

            ResponseStatusException error = assertThrows(ResponseStatusException.class,
                    () -> controller.createDownloadUrl(9L, 7L, session));

            assertEquals(404, error.getStatusCode().value(), "Status must remain unavailable: " + status);
        }
        verifyNoInteractions(presigner);
    }

    @Test
    void repeatedCompletionDoesNotReprocessExpiredDocument() {
        ProjectDocument doc = pendingDocument();
        doc.scanStatus = DocumentScanStatus.EXPIRED;
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));

        var result = controller.completeUpload(9L, 7L, session);

        assertEquals("EXPIRED", result.get("scanStatus"));
        verify(s3, never()).headObject(any(
                software.amazon.awssdk.services.s3.model.HeadObjectRequest.class));
        verify(documents, never()).updateScanStatusIfCurrent(any(), any(), any());
    }

    @Test
    void repeatedCompletionDoesNotReprocessDocumentAlreadyQueuedForScan() {
        ProjectDocument doc = pendingDocument();
        doc.scanStatus = DocumentScanStatus.PENDING_SCAN;
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(1);

        var result = controller.completeUpload(9L, 7L, session);

        assertEquals("PENDING_SCAN", result.get("scanStatus"));
        verify(s3, never()).headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class));
        verify(documents, never()).save(doc);
    }


    @Test
    void concurrentCompletionReturnsWinningStateWithoutOverwritingIt() {
        ProjectDocument stale = pendingDocument();
        ProjectDocument winner = pendingDocument();
        winner.scanStatus = DocumentScanStatus.PENDING_SCAN;
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L))
                .thenReturn(Optional.of(stale), Optional.of(winner));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(0);
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("application/pdf").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37}));

        var result = controller.completeUpload(9L, 7L, session);

        assertEquals("PENDING_SCAN", result.get("scanStatus"));
        verify(documents).updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN);
        verify(documents, never()).save(any(ProjectDocument.class));
        verify(s3).headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class));
    }

    @Test
    void concurrentCompletionPreservesDocumentAlreadyClaimedForScanning() {
        ProjectDocument stale = pendingDocument();
        ProjectDocument winner = pendingDocument();
        winner.scanStatus = DocumentScanStatus.SCANNING;
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L))
                .thenReturn(Optional.of(stale), Optional.of(winner));
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN)).thenReturn(0);
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("application/pdf").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37}));

        var result = controller.completeUpload(9L, 7L, session);

        assertEquals("SCANNING", result.get("scanStatus"));
        verify(documents).updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_UPLOAD,
                DocumentScanStatus.PENDING_SCAN);
        verify(documents, never()).save(any(ProjectDocument.class));
    }

    @Test
    void documentListingFetchesOnlyCleanScanResults() {
        ProjectDocument clean = pendingDocument();
        clean.scanStatus = DocumentScanStatus.CLEAN;
        when(documents.findByProjectIdAndCustomerIdAndScanStatusOrderByCreatedAtDesc(
                9L, 41L, DocumentScanStatus.CLEAN)).thenReturn(java.util.List.of(clean));

        var result = controller.listDocuments(9L, session);

        assertEquals(1, result.size());
        assertEquals("CLEAN", result.get(0).get("scanStatus"));
        assertEquals(true, result.get(0).get("verified"));
        verify(documents).findByProjectIdAndCustomerIdAndScanStatusOrderByCreatedAtDesc(
                9L, 41L, DocumentScanStatus.CLEAN);
    }

    @Test
    void completionRejectsUploadMissingFromStorageWithoutAdvancingState() {
        ProjectDocument doc = pendingDocument();
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenThrow(software.amazon.awssdk.services.s3.model.S3Exception.builder()
                        .statusCode(404).message("Not Found").build());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.completeUpload(9L, 7L, session));

        assertEquals(409, error.getStatusCode().value());
        assertEquals(DocumentScanStatus.PENDING_UPLOAD, doc.scanStatus);
        verify(documents, never()).updateScanStatusIfCurrent(any(), any(), any());
    }

    @Test
    void completionRejectsStoredContentTypeMismatchWithoutAdvancingState() {
        ProjectDocument doc = pendingDocument();
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("image/png").build());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.completeUpload(9L, 7L, session));

        assertEquals(400, error.getStatusCode().value());
        assertEquals(DocumentScanStatus.PENDING_UPLOAD, doc.scanStatus);
        verify(s3, never()).getObjectAsBytes(any(
                software.amazon.awssdk.services.s3.model.GetObjectRequest.class));
        verify(documents, never()).updateScanStatusIfCurrent(any(), any(), any());
    }

    @Test
    void unauthenticatedCustomerCannotListDocuments() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(null);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.listDocuments(9L, session));

        assertEquals(401, error.getStatusCode().value());
        verifyNoInteractions(projects, documents);
    }

    @Test
    void uploadUrlRejectsFractionalFileSize() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createUploadUrl(9L,
                        Map.of("contentType", "application/pdf", "sizeBytes", 12.5,
                                "fileName", "fractional.pdf"), session));

        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(presigner);
        verify(documents, never()).save(any(ProjectDocument.class));
    }

    @Test
    void uploadUrlRejectsNonFiniteFileSize() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createUploadUrl(9L,
                        Map.of("contentType", "application/pdf", "sizeBytes", Double.NaN,
                                "fileName", "nan.pdf"), session));

        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(presigner);
        verify(documents, never()).save(any(ProjectDocument.class));
    }

    private ProjectDocument pendingDocument() {
        ProjectDocument doc = new ProjectDocument();
        doc.id = 7L;
        doc.customerId = 41L;
        doc.projectId = 9L;
        doc.objectKey = "customers/41/projects/9/random.pdf";
        doc.originalFileName = "drawing.pdf";
        doc.contentType = "application/pdf";
        doc.expectedSizeBytes = 2048L;
        doc.scanStatus = DocumentScanStatus.PENDING_UPLOAD;
        return doc;
    }
}
