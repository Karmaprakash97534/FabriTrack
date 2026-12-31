package in.fabritrack.repo;
import in.fabritrack.model.EnquiryAssignment;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface EnquiryAssignmentRepository extends JpaRepository<EnquiryAssignment,Long> {
 Optional<EnquiryAssignment> findByEnquiryIdAndSupplierIdAndStatus(Long enquiryId,Long supplierId,String status);
 Optional<EnquiryAssignment> findByEnquiryIdAndSupplierId(Long enquiryId,Long supplierId);
 List<EnquiryAssignment> findBySupplierIdAndStatusOrderByAssignedAtDesc(Long supplierId,String status);
 List<EnquiryAssignment> findByEnquiryIdOrderByAssignedAtDesc(Long enquiryId);
}