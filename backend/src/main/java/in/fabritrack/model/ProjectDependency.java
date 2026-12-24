package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "project_dependency", uniqueConstraints =
    @UniqueConstraint(name = "uk_project_dependency_pair", columnNames = {"project_id", "depends_on_project_id"}))
public class ProjectDependency {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "project_id", nullable = false)
    public Long projectId;

    @Column(name = "depends_on_project_id", nullable = false)
    public Long dependsOnProjectId;

    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
}