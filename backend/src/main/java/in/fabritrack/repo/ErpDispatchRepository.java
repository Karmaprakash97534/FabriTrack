package in.fabritrack.repo;
import in.fabritrack.model.ErpDispatch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ErpDispatchRepository extends JpaRepository<ErpDispatch,Long> {
 List<ErpDispatch> findByProductionOrderIdOrderByDispatchDateDesc(Long productionOrderId);
}