package in.fabritrack.repo;

import in.fabritrack.model.ErpPurchaseOrderLine;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ErpPurchaseOrderLineRepository extends JpaRepository<ErpPurchaseOrderLine, Long> {
    List<ErpPurchaseOrderLine> findByPurchaseOrderIdOrderByIdAsc(Long purchaseOrderId);
}