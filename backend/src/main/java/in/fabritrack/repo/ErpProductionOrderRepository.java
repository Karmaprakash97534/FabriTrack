package in.fabritrack.repo;
import in.fabritrack.model.ErpProductionOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ErpProductionOrderRepository extends JpaRepository<ErpProductionOrder,Long> { Optional<ErpProductionOrder> findByOrderNumberIgnoreCase(String orderNumber); }