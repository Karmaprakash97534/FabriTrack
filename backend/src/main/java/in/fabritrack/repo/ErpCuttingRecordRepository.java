package in.fabritrack.repo;

import in.fabritrack.model.ErpCuttingRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ErpCuttingRecordRepository extends JpaRepository<ErpCuttingRecord,Long> {
    List<ErpCuttingRecord> findByProductionOrderIdOrderByCreatedAtDesc(Long productionOrderId);
}