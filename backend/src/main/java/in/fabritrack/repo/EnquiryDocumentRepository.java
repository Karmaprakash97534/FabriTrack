package in.fabritrack.repo;

import in.fabritrack.model.EnquiryDocument;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnquiryDocumentRepository extends JpaRepository<EnquiryDocument, Long> {
    Optional<EnquiryDocument> findByIdAndEnquiryId(Long id, Long enquiryId);
    Optional<EnquiryDocument> findByIdAndEnquiryIdAndCustomerId(Long id, Long enquiryId, Long customerId);
    List<EnquiryDocument> findByEnquiryIdAndCustomerIdAndVerifiedTrueOrderByCreatedAtDesc(Long enquiryId, Long customerId);
    List<EnquiryDocument> findByEnquiryIdAndVerifiedTrueOrderByCreatedAtDesc(Long enquiryId);
}
