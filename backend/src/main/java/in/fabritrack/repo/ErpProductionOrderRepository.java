package in.fabritrack.repo;
import in.fabritrack.model.ErpProductionOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface ErpProductionOrderRepository extends JpaRepository<ErpProductionOrder,Long> {
 Optional<ErpProductionOrder> findByOrderNumberIgnoreCase(String orderNumber);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select o from ErpProductionOrder o where o.id = :id")
 Optional<ErpProductionOrder> findByIdForUpdate(@Param("id") Long id);
}