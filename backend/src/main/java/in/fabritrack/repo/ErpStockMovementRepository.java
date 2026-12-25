package in.fabritrack.repo;
import in.fabritrack.model.ErpStockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ErpStockMovementRepository extends JpaRepository<ErpStockMovement,Long> { List<ErpStockMovement> findByMaterialIdOrderByCreatedAtDesc(Long materialId); java.util.Optional<ErpStockMovement> findByIdempotencyKey(String idempotencyKey); }