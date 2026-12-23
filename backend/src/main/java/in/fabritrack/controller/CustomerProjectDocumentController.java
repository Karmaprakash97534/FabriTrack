package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectDocument;
import in.fabritrack.repo.ProjectDocumentRepository;
import in.fabritrack.repo.ProjectRepository;
import in.fabritrack.service.S3DocumentStorageService;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/customer/projects/{projectId}/documents")
public class CustomerProjectDocumentController {
    private static final String SESSION_CUSTOMER_ID = "FABRITRACK_CUSTOMER_ID";
    private final ProjectRepository projects;
    private final ProjectDocumentRepository documents;
    private final S3DocumentStorageService storage;

    public CustomerProjectDocumentController(ProjectRepository projects,
            ProjectDocumentRepository documents, S3DocumentStorageService storage) {
        this.projects = projects;
        this.documents = documents;
        this.storage = storage;
    }

    @GetMapping
    public List<Map<String, Object>> list(@PathVariable Long projectId, HttpSession session) {
        Long customerId = customerId(session);
        requireOwnedProject(projectId, customerId);
        return documents.findByProjectIdAndCustomerIdOrderByCreatedAtDesc(projectId, customerId)
                .stream().filter(d -> "AVAILABLE".equals(d.status))
                .map(d -> Map.<String, Object>of("id", d.id, "fileName", d.fileName,
                        "contentType", d.contentType, "fileSize", d.fileSize, "createdAt", d.createdAt))
                .toList();
    }

    @GetMapping("/{documentId}/download-url")
    public Map<String, Object> downloadUrl(@PathVariable Long projectId,
            @PathVariable Long documentId, HttpSession session) {
        Long customerId = customerId(session);
        requireOwnedProject(projectId, customerId);
        ProjectDocument document = documents.findByIdAndProjectIdAndCustomerId(
                documentId, projectId, customerId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        if (!"AVAILABLE".equals(document.status)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
        }
        return Map.of("downloadUrl", storage.createDownloadUrl(document), "expiresInSeconds", 300);
    }

    private void requireOwnedProject(Long projectId, Long customerId) {
        Project project = projects.findById(projectId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
        if (!Objects.equals(project.customerId, customerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found");
        }
    }

    private Long customerId(HttpSession session) {
        Object id = session.getAttribute(SESSION_CUSTOMER_ID);
        if (!(id instanceof Long customerId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to your customer account.");
        }
        return customerId;
    }
}
