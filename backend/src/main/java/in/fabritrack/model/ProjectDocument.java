package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "project_documents", indexes = {
    @Index(name = "idx_project_document_owner", columnList = "customerId,projectId"),
    @Index(name = "idx_project_document_key", columnList = "objectKey", unique = true)
})
public class ProjectDocument {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long customerId;

    @Column(nullable = false)
    public Long projectId;

    @Column(nullable = false, unique = true, length = 512)
    public String objectKey;

    @Column(nullable = false, length = 180)
    public String originalFileName;

    @Column(nullable = false, length = 100)
    public String contentType;

    @Column(nullable = false)
    public long expectedSizeBytes;

    @Column(nullable = false)
    public boolean verified = false;

    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();

    public LocalDateTime verifiedAt;
}
