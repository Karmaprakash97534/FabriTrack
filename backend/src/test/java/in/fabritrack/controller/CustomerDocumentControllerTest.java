package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectDocument;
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
    void completionVerifiesStoredSizeAndContentTypeThenPersists() {
        ProjectDocument doc = pendingDocument();
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("application/pdf").build());

        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37}));

        var result = controller.completeUpload(9L, 7L, session);

        assertTrue(doc.verified);
        assertNotNull(doc.verifiedAt);
        assertEquals(7L, result.get("documentId"));
        verify(documents).save(doc);
    }

    @Test
    void completionRejectsFileWithUnexpectedSize() {
        ProjectDocument doc = pendingDocument();
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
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
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("image/png").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}));

        controller.completeUpload(9L, 7L, session);

        assertTrue(doc.verified);
        verify(documents).save(doc);
    }

    @Test
    void completionAcceptsValidJpegSignature() {
        ProjectDocument doc = pendingDocument();
        doc.contentType = "image/jpeg";
        doc.originalFileName = "drawing.jpg";
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));
        when(s3.headObject(any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("image/jpeg").build());
        when(s3.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                        new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x00, 0x00, 0x00, 0x00}));

        controller.completeUpload(9L, 7L, session);

        assertTrue(doc.verified);
        verify(documents).save(doc);
    }

    @Test
    void missingCustomerSessionIsRejectedBeforeProjectLookup() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(null);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.listDocuments(9L, session));

        assertEquals(401, error.getStatusCode().value());
        verify(customers, never()).existsById(anyLong());
        verify(projects, never()).findById(anyLong());
        verify(documents, never()).findByProjectIdAndCustomerIdAndVerifiedTrueOrderByCreatedAtDesc(anyLong(), anyLong());
    }

    @Test
    void malformedCustomerSessionIsRejectedBeforeProjectLookup() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn("41");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.listDocuments(9L, session));

        assertEquals(401, error.getStatusCode().value());
        verify(customers, never()).existsById(anyLong());
        verify(projects, never()).findById(anyLong());
    }

    @Test
    void deletedCustomerSessionIsRejectedBeforeProjectLookup() {
        when(customers.existsById(41L)).thenReturn(false);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.listDocuments(9L, session));

        assertEquals(401, error.getStatusCode().value());
        verify(projects, never()).findById(anyLong());
        verify(documents, never()).findByProjectIdAndCustomerIdAndVerifiedTrueOrderByCreatedAtDesc(anyLong(), anyLong());
    }

    @Test
    void customerCannotDownloadAnotherCustomersDocument() {
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createDownloadUrl(9L, 7L, session));

        assertEquals(404, error.getStatusCode().value());
        verify(presigner, never()).presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class));
    }

    @Test
    void customerCannotDownloadUnverifiedDocument() {
        ProjectDocument doc = pendingDocument();
        when(documents.findByIdAndProjectIdAndCustomerId(7L, 9L, 41L)).thenReturn(Optional.of(doc));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createDownloadUrl(9L, 7L, session));

        assertEquals(404, error.getStatusCode().value());
        verify(presigner, never()).presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class));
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
        verify(documents, never()).findByProjectIdAndCustomerIdAndVerifiedTrueOrderByCreatedAtDesc(9L, 41L);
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
        return doc;
    }
}
