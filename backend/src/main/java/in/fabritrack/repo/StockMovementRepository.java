package in.fabritrack.repo;
import in.fabritrack.model.StockMovement;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;
public interface StockMovementRepository extends JpaRepository<StockMovement,Long> {
 @Query("select coalesce(sum(case when s.movementType='IN' then s.quantity else -s.quantity end),0) from StockMovement s where s.materialId=:materialId and s.warehouseId=:warehouseId")
 BigDecimal getBalance(@Param("materialId") Long materialId,@Param("warehouseId") Long warehouseId);
 List<StockMovement> findTop200ByOrderByCreatedAtDesc();
}