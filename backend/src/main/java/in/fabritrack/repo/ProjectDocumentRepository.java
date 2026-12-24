package in.fabritrack.repo;

import in.fabritrack.model.DocumentScanStatus;
import in.fabritrack.model.ProjectDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProjectDocumentRepository extends JpaRepository<ProjectDocument, Long> {
    Optional<ProjectDocument> findByObjectKey(String objectKey);
    Optional<ProjectDocument> findByIdAndProjectIdAndCustomerId(Long id, Long projectId, Long customerId);
    List<ProjectDocument> findByProjectIdAndCustomerIdAndScanStatusOrderByCreatedAtDesc(
            Long projectId, Long customerId, DocumentScanStatus scanStatus);
}
