package in.fabritrack.repo;

import in.fabritrack.model.DocumentScanStatus;
import in.fabritrack.model.ProjectDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

public interface ProjectDocumentRepository extends JpaRepository<ProjectDocument, Long> {
    Optional<ProjectDocument> findByObjectKey(String objectKey);
    Optional<ProjectDocument> findByIdAndProjectIdAndCustomerId(Long id, Long projectId, Long customerId);
    List<ProjectDocument> findByProjectIdAndCustomerIdAndScanStatusOrderByCreatedAtDesc(
            Long projectId, Long customerId, DocumentScanStatus scanStatus);

    /**
     * Compare-and-set transition: a stale or duplicate worker result updates zero rows.
     * Callers must validate the transition with DocumentScanStateMachine first.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update ProjectDocument d set d.scanStatus = :target where d.id = :id and d.scanStatus = :expected")
    int updateScanStatusIfCurrent(@Param("id") Long id,
                                  @Param("expected") DocumentScanStatus expected,
                                  @Param("target") DocumentScanStatus target);
}
