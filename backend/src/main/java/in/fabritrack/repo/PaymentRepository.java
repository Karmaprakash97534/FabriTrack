package in.fabritrack.repo;
import in.fabritrack.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface PaymentRepository extends JpaRepository<Payment,Long> {
 List<Payment> findByQuotationId(Long quotationId);
}
