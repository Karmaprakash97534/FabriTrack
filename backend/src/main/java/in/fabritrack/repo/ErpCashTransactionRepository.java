package in.fabritrack.repo;
import in.fabritrack.model.ErpCashTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
public interface ErpCashTransactionRepository extends JpaRepository<ErpCashTransaction,Long> {
 List<ErpCashTransaction> findByTransactionDateBetweenOrderByTransactionDateAscCreatedAtAsc(LocalDate from,LocalDate to);
 List<ErpCashTransaction> findBySourceTypeAndSourceIdOrderByTransactionDateAscCreatedAtAsc(String sourceType,Long sourceId);
}