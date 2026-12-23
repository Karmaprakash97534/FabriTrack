package in.fabritrack.repo;
import in.fabritrack.model.Quotation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface QuotationRepository extends JpaRepository<Quotation,Long> {
 List<Quotation> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}
