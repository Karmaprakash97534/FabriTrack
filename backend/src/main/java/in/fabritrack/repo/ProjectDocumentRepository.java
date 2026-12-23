package in.fabritrack.repo;

import in.fabritrack.model.ProjectDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProjectDocumentRepository extends JpaRepository<ProjectDocument, Long> {
    List<ProjectDocument> findByProjectIdAndCustomerIdOrderByCreatedAtDesc(Long projectId, Long customerId);
    Optional<ProjectDocument> findByIdAndProjectIdAndCustomerId(Long id, Long projectId, Long customerId);
}
