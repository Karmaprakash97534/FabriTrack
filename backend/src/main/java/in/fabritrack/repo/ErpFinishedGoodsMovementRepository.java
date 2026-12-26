package in.fabritrack.repo;

import in.fabritrack.model.ErpFinishedGoodsMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ErpFinishedGoodsMovementRepository extends JpaRepository<ErpFinishedGoodsMovement,Long> {
    List<ErpFinishedGoodsMovement> findByProductionOrderIdOrderByCreatedAtDesc(Long productionOrderId);
    List<ErpFinishedGoodsMovement> findByProductCodeIgnoreCaseOrderByCreatedAtDesc(String productCode);
}