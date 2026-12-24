package in.fabritrack.repo;
import in.fabritrack.model.ErpJobCard;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ErpJobCardRepository extends JpaRepository<ErpJobCard,Long> { List<ErpJobCard> findByProductionOrderIdOrderByCreatedAtAsc(Long productionOrderId); }