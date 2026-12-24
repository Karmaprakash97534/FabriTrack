package in.fabritrack.repo;

import in.fabritrack.model.ErpPurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ErpPurchaseOrderRepository extends JpaRepository<ErpPurchaseOrder, Long> {
    List<ErpPurchaseOrder> findAllByOrderByCreatedAtDesc();
}