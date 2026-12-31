package in.fabritrack.repo;
import in.fabritrack.model.Quotation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface QuotationRepository extends JpaRepository<Quotation,Long> {
 List<Quotation> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select q from Quotation q where q.id = :id")
 Optional<Quotation> findByIdForUpdate(@Param("id") Long id);
}
