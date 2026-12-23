package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectDocument;
import in.fabritrack.repo.ProjectDocumentRepository;
import in.fabritrack.repo.ProjectRepository;
import in.fabritrack.service.S3DocumentStorageService;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/projects/{projectId}/documents")
public class AdminProjectDocumentController {
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private final ProjectRepository projects;
    private final ProjectDocumentRepository documents;
    private final S3DocumentStorageService storage;

    public AdminProjectDocumentController(ProjectRepository projects,
            ProjectDocumentRepository documents, S3DocumentStorageService storage) {
        this.projects = projects;
        this.documents = documents;
        this.storage = storage;
    }

    @PostMapping("/upload-url")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createUploadUrl(@PathVariable Long projectId,
            @RequestBody UploadRequest request) {
        Project project = projects.findById(projectId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
        String fileName = request.fileName() == null ? "" : request.fileName().trim();
        String contentType = request.contentType() == null ? "" : request.contentType().toLowerCase(Locale.ROOT);
        if (fileName.isBlank() || fileName.length() > 180 || fileName.contains("/") || fileName.contains("\\")
                || fileName.contains("..")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name.");
        }
        if (!("application/pdf".equals(contentType) || "image/jpeg".equals(contentType)
                || "image/png".equals(contentType))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF, JPEG and PNG files are allowed.");
        }
        if (request.fileSize() == null || request.fileSize() < 1 || request.fileSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File size must be between 1 byte and 10 MB.");
        }
        String extension = switch (contentType) {
            case "application/pdf" -> ".pdf";
            case "image/jpeg" -> ".jpg";
            default -> ".png";
        };
        ProjectDocument document = new ProjectDocument();
        document.projectId = projectId;
        document.customerId = project.customerId;
        document.fileName = fileName;
        document.contentType = contentType;
        document.fileSize = request.fileSize();
        document.objectKey = storage.newObjectKey(projectId, extension);
        String uploadUrl = storage.createUploadUrl(document);
        documents.save(document);
        return Map.of("documentId", document.id, "uploadUrl", uploadUrl,
                "method", "PUT", "expiresInSeconds", 600);
    }

    @PostMapping("/{documentId}/complete")
    public Map<String, Object> completeUpload(@PathVariable Long projectId,
            @PathVariable Long documentId) {
        ProjectDocument document = documents.findById(documentId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        if (!document.projectId.equals(projectId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
        }
        storage.verifyUploadedObject(document);
        document.status = "AVAILABLE";
        documents.save(document);
        return Map.of("documentId", document.id, "status", document.status);
    }

    public record UploadRequest(String fileName, String contentType, Long fileSize) {}
}
