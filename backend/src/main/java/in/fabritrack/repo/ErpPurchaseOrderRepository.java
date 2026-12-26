package in.fabritrack.repo;

import in.fabritrack.model.ErpPurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;

public interface ErpPurchaseOrderRepository extends JpaRepository<ErpPurchaseOrder, Long> {
    List<ErpPurchaseOrder> findAllByOrderByCreatedAtDesc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ErpPurchaseOrder o where o.id = :id")
    java.util.Optional<ErpPurchaseOrder> findByIdForUpdate(@Param("id") Long id);
}