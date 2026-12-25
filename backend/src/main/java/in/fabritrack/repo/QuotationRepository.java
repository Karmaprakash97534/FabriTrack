package in.fabritrack.repo;
import in.fabritrack.model.Quotation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;
public interface QuotationRepository extends JpaRepository<Quotation,Long> {
 List<Quotation> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select q from Quotation q where q.id = :quotationId")
 Optional<Quotation> findByIdForUpdate(@Param("quotationId") Long quotationId);
}
