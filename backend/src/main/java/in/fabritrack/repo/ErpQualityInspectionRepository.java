package in.fabritrack.repo;

import in.fabritrack.model.ErpQualityInspection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ErpQualityInspectionRepository extends JpaRepository<ErpQualityInspection,Long> {
    List<ErpQualityInspection> findByProductionOrderIdOrderByInspectionDateDesc(Long productionOrderId);
}