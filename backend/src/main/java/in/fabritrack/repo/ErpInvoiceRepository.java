package in.fabritrack.repo;
import in.fabritrack.model.ErpInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
public interface ErpInvoiceRepository extends JpaRepository<ErpInvoice,Long> {
 List<ErpInvoice> findByDispatchIdOrderByCreatedAtDesc(Long dispatchId);
 boolean existsByInvoiceNumberIgnoreCase(String invoiceNumber);
 List<ErpInvoice> findByInvoiceDateBetweenOrderByInvoiceDateAsc(LocalDate from, LocalDate to);
}