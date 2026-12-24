package in.fabritrack.repo;
import in.fabritrack.model.ErpInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ErpInvoiceRepository extends JpaRepository<ErpInvoice,Long> {
 List<ErpInvoice> findByDispatchIdOrderByCreatedAtDesc(Long dispatchId);
}