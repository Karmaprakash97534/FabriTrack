package in.fabritrack.repo;
import in.fabritrack.model.Quotation;
import org.springframework.data.jpa.repository.JpaRepository;
public interface QuotationRepository extends JpaRepository<Quotation,Long> {}
