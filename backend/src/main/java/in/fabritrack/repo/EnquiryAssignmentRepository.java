package in.fabritrack.repo;

import in.fabritrack.model.EnquiryAssignment;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface EnquiryAssignmentRepository extends JpaRepository<EnquiryAssignment,Long> {
 Optional<EnquiryAssignment> findByEnquiryIdAndSupplierIdAndStatus(Long enquiryId,Long supplierId,String status);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select a from EnquiryAssignment a where a.enquiryId = :enquiryId and a.supplierId = :supplierId and a.status = :status")
 Optional<EnquiryAssignment> findAssignedForUpdate(@Param("enquiryId") Long enquiryId,
     @Param("supplierId") Long supplierId, @Param("status") String status);

 Optional<EnquiryAssignment> findByEnquiryIdAndSupplierId(Long enquiryId,Long supplierId);
 List<EnquiryAssignment> findBySupplierIdAndStatusOrderByAssignedAtDesc(Long supplierId,String status);
 List<EnquiryAssignment> findByEnquiryIdOrderByAssignedAtDesc(Long enquiryId);
}
