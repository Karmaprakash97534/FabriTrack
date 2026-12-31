package in.fabritrack.repo;
import in.fabritrack.model.Quotation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface QuotationRepository extends JpaRepository<Quotation,Long> {
 List<Quotation> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
 boolean existsByEnquiryIdAndSupplierIdAndStatusIn(Long enquiryId, Long supplierId, java.util.Collection<String> statuses);
}
