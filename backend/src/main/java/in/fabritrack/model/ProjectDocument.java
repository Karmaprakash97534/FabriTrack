package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "project_documents", indexes = {
    @Index(name = "idx_project_documents_project", columnList = "projectId"),
    @Index(name = "idx_project_documents_customer", columnList = "customerId")
})
public class ProjectDocument {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false)
    public Long projectId;
    @Column(nullable = false)
    public Long customerId;
    @Column(nullable = false, length = 500)
    public String objectKey;
    @Column(nullable = false, length = 180)
    public String fileName;
    @Column(nullable = false, length = 100)
    public String contentType;
    @Column(nullable = false)
    public Long fileSize;
    @Column(nullable = false, length = 20)
    public String status = "PENDING";
    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
}
